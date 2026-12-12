using FixNear.Domain.Enums;
using FixNear.Domain.Models.Customers;
using FixNear.Domain.Models.Identity;
using FixNear.Domain.Models.Locations;
using FixNear.Domain.Models.Managers;
using FixNear.Domain.Models.Shops;
using FixNear.Domain.Models.Technicians;
using FixNear.Features.Auth.DTOs;
using FixNear.Features.Auth.Interfaces;
using FixNear.Infrastructure.Geocoding;
using FixNear.Infrastructure.Persistence;
using FixNear.Infrastructure.Security;
using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;
using System.Data;
using System.Security.Cryptography;
using System.Text.Json;

namespace FixNear.Features.Auth.Services
{
    public class AuthService : IAuthService
    {
        private readonly FixNearDbContext _context;
        private readonly IJwtService _jwtService;
        private readonly IEmailService _emailService;
        private readonly IAddressLocationService _addressLocationService;

        public AuthService(FixNearDbContext context, IJwtService jwtService, IEmailService emailService, IAddressLocationService addressLocationService)
        {
            _context = context;
            _jwtService = jwtService;
            _emailService = emailService;
            _addressLocationService = addressLocationService;
        }


        //Phương thức dùng chung khi đăng ký
        private async Task RegisterAsyncCore(RegisterAccountRequestDto request, AccountRegistrationType registrationType, RegistrationData registrationData)
        {
            // Chuẩn hóa email và số điện thoại
            var email = request.Email.Trim().ToLowerInvariant();

            var phone = string.IsNullOrWhiteSpace(request.Phone)
                ? null
                : request.Phone.Trim();

            // Kiểm tra email và số điện thoại đã tồn tại
            var existingUser = await _context.User.AnyAsync(u =>
                (u.Email != null && u.Email.ToLower() == email) ||
                (phone != null && u.Phone == phone));

            if (existingUser)
                throw new InvalidOperationException("Email hoặc số điện thoại đã được sử dụng");

            // Kiểm tra địa chỉ đối với Customer và Shop
            if (registrationType == AccountRegistrationType.Customer)
            {
                if (!registrationData.ProvinceId.HasValue || !registrationData.WardId.HasValue ||
                    string.IsNullOrWhiteSpace(registrationData.AddressLine) ||
                    string.IsNullOrWhiteSpace(registrationData.RecipientName) ||
                    string.IsNullOrWhiteSpace(registrationData.RecipientPhone))
                        throw new InvalidOperationException("Thông tin địa chỉ không hợp lệ");

                var validWard = await _context.Ward.AnyAsync(w =>
                    w.WardId == registrationData.WardId.Value &&
                    w.ProvinceId == registrationData.ProvinceId.Value);

                if (!validWard)
                    throw new InvalidOperationException("Phường/Xã không thuộc Tỉnh/Thành phố đã chọn");
            }

            var now = DateTime.UtcNow;

            // Tìm những yêu cầu đăng ký OTP chưa sử dụng
            var oldVerifications = await _context.EmailVerifications
                .Where(e =>
                    e.Email == email &&
                    e.Purpose == EmailVerificationPurpose.Register &&
                    !e.IsUsed)
                .ToListAsync();

            // Kiểm tra thời gian chờ 60 giây
            var latestVerification = oldVerifications
                .OrderByDescending(e => e.CreatedAt)
                .FirstOrDefault();

            if (latestVerification != null &&
                latestVerification.CreatedAt.AddSeconds(60) > now)
            {
                throw new InvalidOperationException(
                    "Vui lòng chờ 60 giây trước khi yêu cầu gửi lại OTP");
            }

            //Hash mật khẩu
            var passwordHasher = new PasswordHasher<User>();
            var temporaryUser = new User();

            var passwordHash = passwordHasher.HashPassword( temporaryUser, request.Password);

            //Bổ sung thông tin chung vào RegistrationData
            registrationData.RegistrationType = registrationType;
            registrationData.FullName = request.FullName;
            registrationData.Email = email;
            registrationData.Phone = phone;
            registrationData.DateOfBirth = request.DateOfBirth;

            registrationData.Gender = request.Gender.HasValue
                ? request.Gender.Value == Gender.Male
                : null;

            registrationData.PasswordHash = passwordHash;

            //Vô hiệu hóa OTP cũ
            foreach (var verification in oldVerifications)
                verification.IsUsed = true;

            //Tạo OTP mới
            var otp = RandomNumberGenerator.GetInt32(0, 1_000_000).ToString("D6");

            // Tạo bản ghi EmailVerification
            var verificationRequest = new EmailVerification
            {
                Email = email,
                Purpose = EmailVerificationPurpose.Register,
                RegistrationType = registrationType,
                RegistrationData = JsonSerializer.Serialize(registrationData),
                ExpiresAt = now.AddMinutes(5),
                CreatedAt = now,
                FailedAttempts = 0,
                IsUsed = false
            };

            //Hash OTP
            var otpHasher = new PasswordHasher<EmailVerification>();

            verificationRequest.OtpHash = otpHasher.HashPassword( verificationRequest, otp);

            //Lưu yêu cầu xác thực
            _context.EmailVerifications.Add(verificationRequest);

            await _context.SaveChangesAsync();

            // Gửi OTP qua email
            await _emailService.SendVerificationCodeAsync(email, otp);
        }

        //Đăng ký Customer
        public Task RegisterAsync(RegisterCustomerRequestDto request)
        {
            var registrationData = new RegistrationData
            {
                ProvinceId = request.ProvinceId,
                WardId = request.WardId,
                AddressLine = request.AddressLine,
                RecipientName = request.RecipientName,
                RecipientPhone = request.RecipientPhone
            };

            return RegisterAsyncCore(request, AccountRegistrationType.Customer, registrationData);
        }

        //Đăng ký Shop
        public Task RegisterAsync(RegisterShopRequestDto request) => RegisterPartnerAsync(request);

        public Task RegisterPartnerAsync(RegisterAccountRequestDto request) =>
            RegisterAsyncCore(request, AccountRegistrationType.Partner, new RegistrationData());

        //Đăng ký Technician
        public Task RegisterAsync(RegisterTechnicianRequestDto request)
        {
            var registrationData = new RegistrationData
            {
                ExperienceYears = request.ExperienceYears,
                Introduction = request.Introduction,
                ServiceIds = request.ServiceIds
            };

            return RegisterAsyncCore(request, AccountRegistrationType.Technician, registrationData);
        }

        //Xác thực email
        public async Task VerifyEmailAsync(VerifyEmailRequestDto request)
        {
            var email = request.Email.Trim().ToLowerInvariant();
            var now = DateTime.UtcNow;
            int? createdAddressId = null;

            //Mở transaction để bảo vệ quá trình xác thực
            await using var transaction = await _context.Database.BeginTransactionAsync(IsolationLevel.Serializable);

            //Tìm yêu cầu xác thực email gần nhất
            var verification = await _context.EmailVerifications
                .Where(e =>
                    e.Email == email &&
                    e.Purpose == EmailVerificationPurpose.Register &&
                    !e.IsUsed)
                .OrderByDescending(e => e.CreatedAt)
                .FirstOrDefaultAsync();

            if (verification == null)
                throw new InvalidOperationException("Không tìm thấy yêu cầu xác thực hợp lệ");

            //Kiểm tra mã OTP hết hạn
            if (verification.ExpiresAt <= DateTime.UtcNow)
            {
                verification.IsUsed = true;
                await _context.SaveChangesAsync();
                await transaction.CommitAsync();

                throw new InvalidOperationException("Mã OTP đã hết hạn");
            }

            //Kiểm tra số lần nhập sai OTP
            if (verification.FailedAttempts >= 5)
            {
                verification.IsUsed = true;
                await _context.SaveChangesAsync();
                await transaction.CommitAsync();

                throw new InvalidOperationException("Bạn đã nhập sai OTP quá số lần cho phép");
            }

            //Kiểm tra mã OTP
            var otpHasher = new PasswordHasher<EmailVerification>();

            var otpResult = otpHasher.VerifyHashedPassword(verification, verification.OtpHash, request.Otp);

            if (otpResult == PasswordVerificationResult.Failed)
            {
                verification.FailedAttempts++;

                if (verification.FailedAttempts >= 5)
                    verification.IsUsed = true;

                await _context.SaveChangesAsync();
                await transaction.CommitAsync();

                throw new InvalidOperationException( verification.FailedAttempts >= 5 ? "Bạn đã nhập sai OTP quá số lần cho phép" : "Mã OTP không chính xác");
            }

            //Lấy thông tin đăng ký đã lưu tạm
            var registrationData = JsonSerializer.Deserialize<RegistrationData>(verification.RegistrationData!);

            if (registrationData == null)
            {
                verification.IsUsed = true;
                await _context.SaveChangesAsync();
                await transaction.CommitAsync();
                throw new InvalidOperationException("Dữ liệu đăng ký không hợp lệ");
            }

            //Kiểm tra loại tài khoản
            if(registrationData.RegistrationType != verification.RegistrationType)
            {
                verification.IsUsed = true;
                await _context.SaveChangesAsync();
                await transaction.CommitAsync();
                throw new InvalidOperationException("Loại tài khoản đăng ký không hợp lệ");
            }

            //Kiểm tra lại email và số điện thoại trước khi tạo người dùng mới
            var existingUser = await _context.User.AnyAsync(u =>
                    u.Email == email ||
                    (registrationData.Phone != null && u.Phone == registrationData.Phone));

            if (existingUser)
            {
                verification.IsUsed = true;
                await _context.SaveChangesAsync();
                await transaction.CommitAsync();
                throw new InvalidOperationException("Email hoặc số điện thoại đã được sử dụng");
            }

            //Xác định RoleType
            var roleType = registrationData.RegistrationType switch
            {
                AccountRegistrationType.Customer => RoleType.Customer,
                AccountRegistrationType.Partner => RoleType.Manager,
                AccountRegistrationType.Technician => RoleType.Technician,
                _ => throw new InvalidOperationException("Loại tài khoản không được hỗ trợ")
            };

            // Kiểm tra chuyên môn của Technician
            if (registrationData.RegistrationType == AccountRegistrationType.Technician)
            {
                var serviceIds = registrationData.ServiceIds;

                // Kiểm tra ID trùng
                if (serviceIds.Distinct().Count() != serviceIds.Count)
                    throw new InvalidOperationException("Danh sách chuyên môn không được chứa ID trùng");

                // Kiểm tra các dịch vụ có tồn tại và đang hoạt động
                if (serviceIds.Count > 0)
                {
                    var validServiceCount = await _context.Service
                        .CountAsync(s =>serviceIds.Contains(s.ServiceId) && s.IsActive);

                    if (validServiceCount != serviceIds.Count)
                        throw new InvalidOperationException("Một hoặc nhiều dịch vụ không tồn tại hoặc đã ngừng hoạt động");
                }
            }

            //Tạo user
            var user = new User
            {
                FullName = registrationData.FullName,
                Email = registrationData.Email,
                Phone = registrationData.Phone,
                DateOfBirth = registrationData.DateOfBirth,
                Gender = registrationData.Gender,
                PasswordHash = registrationData.PasswordHash,
                RoleType = (int) roleType,
                Status = (int)UserStatus.Active
            };

            _context.User.Add(user);
            await _context.SaveChangesAsync();

            // Tạo hồ sơ và dữ liệu theo loại tài khoản
            switch (registrationData.RegistrationType)
            {
                case AccountRegistrationType.Customer:
                    {
                        // Tạo CustomerProfile
                        var customerProfile = new CustomerProfile
                        {
                            UserId = user.UserId,
                            CreatedAt = now
                        };

                        _context.CustomerProfile.Add(customerProfile);
                        await _context.SaveChangesAsync();

                        // Tạo địa chỉ Customer
                        var address = new Address
                        {
                            OwnerType = 1,
                            CustomerId = customerProfile.CustomerId,
                            ProvinceId = registrationData.ProvinceId!.Value,
                            WardId = registrationData.WardId!.Value,
                            AddressLine = registrationData.AddressLine!,
                            RecipientName = registrationData.RecipientName,
                            RecipientPhone = registrationData.RecipientPhone,
                            IsLocked = false,
                            CreatedAt = now
                        };

                        _context.Address.Add(address);
                        await _context.SaveChangesAsync();

                        createdAddressId = address.AddressId;

                        // Đặt địa chỉ mặc định
                        customerProfile.DefaultAddressId = address.AddressId;

                        await _context.SaveChangesAsync();
                        break;
                    }

                case AccountRegistrationType.Partner:
                    {
                        _context.ManagerProfile.Add(new ManagerProfile
                        {
                            UserId = user.UserId,
                            IsPartner = true,
                            CreatedAt = now
                        });
                        break;
                    }

                case AccountRegistrationType.Technician:
                    {
                        // Tạo TechnicianProfile
                        var technicianProfile = new TechnicianProfile
                        {
                            UserId = user.UserId,
                            ExperienceYears = registrationData.ExperienceYears,
                            Introduction = registrationData.Introduction,
                            TechnicianStatus = 1,
                            RatingAverage = 0,
                            CreatedAt = now
                        };

                        _context.TechnicianProfile.Add(technicianProfile);
                        await _context.SaveChangesAsync();

                        // Tạo danh sách chuyên môn
                        if (registrationData.ServiceIds.Count > 0)
                        {
                            var specializations = registrationData.ServiceIds
                                .Select(serviceId => new TechnicianSpecialization
                                {
                                    TechnicianId = technicianProfile.TechnicianId,
                                    ServiceId = serviceId,
                                    CreatedAt = now
                                })
                                .ToList();

                            _context.TechnicianSpecialization.AddRange(specializations);

                            await _context.SaveChangesAsync();
                        }
                        break;
                    }

                default:
                    throw new InvalidOperationException("Loại tài khoản không được hỗ trợ");
            }

            // Đánh dấu email đã xác thực và OTP đã sử dụng
            verification.VerifiedAt = now;
            verification.IsUsed = true;

            await _context.SaveChangesAsync();

            // Hoàn tất transaction
            await transaction.CommitAsync();

            // Lấy tọa độ sau khi hoàn tất đăng ký
            if(createdAddressId.HasValue)
                await _addressLocationService.SaveLocationAsync( createdAddressId.Value);
        }

        public async Task ResendOtpAsync(ResendOtpRequestDto request)
        {
            var email = request.Email.Trim().ToLowerInvariant();
            var now = DateTime.UtcNow;

            //Tìm yêu cầu đăng ký Otp chưa sử dụng gần nhất
            var verification = await _context.EmailVerifications.Where(e =>
                e.Email == email &&
                e.Purpose == EmailVerificationPurpose.Register &&
                !e.IsUsed).OrderByDescending(e => e.CreatedAt).FirstOrDefaultAsync();

            if (verification == null)
                throw new InvalidOperationException("Không tìm thấy yêu cầu đăng ký xác thực");

            //Kiểm tra thời gian chờ 60s
            if (verification.CreatedAt.AddSeconds(60) > now)
                throw new InvalidOperationException("Vui lòng chờ 60 giây trước khi gửi lại OTP");

            //Kiểm tra dữ liệu đăng ký tạm
            if (string.IsNullOrWhiteSpace(verification.RegistrationData))
                throw new InvalidOperationException("Không tìm thấy dữ liệu đăng ký");

            // Vô hiệu hóa OTP cũ
            verification.IsUsed = true;

            // Tạo OTP mới
            var otp = RandomNumberGenerator.GetInt32(0, 1_000_000).ToString("D6");

            var newVerification = new EmailVerification
            {
                Email = email,
                Purpose = EmailVerificationPurpose.Register,
                RegistrationType = verification.RegistrationType,
                RegistrationData = verification.RegistrationData,
                ExpiresAt = now.AddMinutes(5),
                FailedAttempts = 0,
                CreatedAt = now,
                IsUsed = false
            };

            // Hash OTP mới
            var otpHasher = new PasswordHasher<EmailVerification>();

            newVerification.OtpHash = otpHasher.HashPassword(newVerification,otp);

            // Lưu OTP mới và vô hiệu hóa OTP cũ
            _context.EmailVerifications.Add(newVerification);

            await _context.SaveChangesAsync();

            // Gửi OTP mới qua email
            await _emailService.SendVerificationCodeAsync(email, otp);
        }

        public async Task<LoginResponseDto> LoginAsync(LoginRequestDto request)
        {
            if (string.IsNullOrWhiteSpace(request.Email) == string.IsNullOrWhiteSpace(request.Phone))
                throw new InvalidOperationException("Nhập đúng một email hoặc số điện thoại.");
            request.Email = string.IsNullOrWhiteSpace(request.Email) ? null : request.Email.Trim().ToLowerInvariant();
            request.Phone = string.IsNullOrWhiteSpace(request.Phone) ? null : request.Phone.Trim();
            var existingUser = await _context.User
                .FirstOrDefaultAsync(u =>
                    (u.Email != null && u.Email == request.Email) ||
                    (u.Phone != null && u.Phone == request.Phone ));

            if (existingUser == null)
                throw new InvalidOperationException("Người dùng không tồn tại");

            if(existingUser.Status != (int) UserStatus.Active)
                    throw new InvalidOperationException("Người dùng không hợp lệ");
            
            var passwordHasher = new PasswordHasher<User>();
            var result = passwordHasher.VerifyHashedPassword(
                existingUser,
                existingUser.PasswordHash,
                request.Password);
            if (result == PasswordVerificationResult.Failed)
                throw new InvalidOperationException("Mật khẩu không chính xác");

            var token = _jwtService.GenerateToken(existingUser.UserId, existingUser.FullName, existingUser.RoleType);

            return new LoginResponseDto
            {
                UserId = existingUser.UserId,
                FullName = existingUser.FullName,
                RoleType = existingUser.RoleType,
                IsPartner = await _context.ManagerProfile.AnyAsync(m => m.UserId == existingUser.UserId && m.IsPartner),
                Token = token,
            };
        }

        // Refresh-session lifecycle (rotation and revocation)
        private static string NewRefreshToken()=>Convert.ToHexString(RandomNumberGenerator.GetBytes(48));
        private RefreshSession AddRefreshSession(User u,Guid family,DateTime expires,string token){var row=new RefreshSession{UserId=u.UserId,FamilyId=family,TokenHash=TokenHash.Compute(token),PasswordFingerprint=TokenHash.Compute(u.PasswordHash),RoleType=u.RoleType,CreatedAt=DateTime.UtcNow,ExpiresAt=expires};_context.RefreshSessions.Add(row);return row;}
        public async Task IssueSessionAsync(LoginResponseDto result){var u=await _context.User.AsNoTracking().SingleAsync(u=>u.UserId==result.UserId&&u.Status==1);var token=NewRefreshToken();var row=AddRefreshSession(u,Guid.NewGuid(),DateTime.UtcNow.AddDays(30),token);await _context.SaveChangesAsync();result.RefreshToken=token;result.RefreshExpiresAt=row.ExpiresAt;}
        public async Task<LoginResponseDto?> RotateSessionAsync(string token){if(token.Length!=96)return null;var hash=TokenHash.Compute(token);await using var tx=await _context.Database.BeginTransactionAsync(IsolationLevel.Serializable);var row=await _context.RefreshSessions.FromSqlInterpolated($"SELECT * FROM dbo.RefreshSession WITH (UPDLOCK,HOLDLOCK) WHERE TokenHash={hash}").SingleOrDefaultAsync();if(row==null)return null;var now=DateTime.UtcNow;var u=await _context.User.AsNoTracking().SingleOrDefaultAsync(u=>u.UserId==row.UserId);if(row.RevokedAt!=null||row.ExpiresAt<=now.AddSeconds(1)||u==null||u.Status!=1||u.RoleType!=row.RoleType||TokenHash.Compute(u.PasswordHash)!=row.PasswordFingerprint){await _context.RefreshSessions.Where(r=>r.FamilyId==row.FamilyId&&r.RevokedAt==null).ExecuteUpdateAsync(s=>s.SetProperty(r=>r.RevokedAt,now));await tx.CommitAsync();return null;}row.RevokedAt=now;var next=NewRefreshToken();AddRefreshSession(u,row.FamilyId,row.ExpiresAt,next);var result=new LoginResponseDto{UserId=u.UserId,FullName=u.FullName,RoleType=u.RoleType,IsPartner=await _context.ManagerProfile.AnyAsync(m=>m.UserId==u.UserId&&m.IsPartner),Token=_jwtService.GenerateToken(u.UserId,u.FullName,u.RoleType),RefreshToken=next,RefreshExpiresAt=row.ExpiresAt};await _context.SaveChangesAsync();await tx.CommitAsync();return result;}
        public async Task RevokeAllSessionsAsync(int userId){await _context.RefreshSessions.Where(r=>r.UserId==userId&&r.RevokedAt==null).ExecuteUpdateAsync(s=>s.SetProperty(r=>r.RevokedAt,DateTime.UtcNow));}
        public async Task RevokeSessionAsync(string token){if(token.Length!=96)return;var hash=TokenHash.Compute(token);var family=await _context.RefreshSessions.Where(r=>r.TokenHash==hash).Select(r=>(Guid?)r.FamilyId).SingleOrDefaultAsync();if(family.HasValue)await _context.RefreshSessions.Where(r=>r.FamilyId==family.Value&&r.RevokedAt==null).ExecuteUpdateAsync(s=>s.SetProperty(r=>r.RevokedAt,DateTime.UtcNow));}
    }

}
