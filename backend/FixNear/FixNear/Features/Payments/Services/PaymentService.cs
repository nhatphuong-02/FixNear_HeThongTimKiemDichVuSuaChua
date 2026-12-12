using FixNear.Features.Warranties.Services;
using FixNear.Domain.Models.Notifications;
using FixNear.Domain.Enums;

using System.Data;
using FixNear.Domain.Models.Billing;
using FixNear.Features.Payments.DTOs;
using FixNear.Features.Payments.Interfaces;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Payments.Services
{
    public class PaymentService : IPaymentService
    {
        private readonly FixNearDbContext _context;

        // Ma tam thoi, can thong nhat voi nhom
        private const int CashMethod = 1;
        private const int QrMethod = 3; // BANK_TRANSFER theo FixNearDB.sql
        private const int PendingStatus = 1;

        public PaymentService(FixNearDbContext context)
        {
            _context = context;
        }

        // ============================================
        // X14 - TAO YEU CAU THANH TOAN
        // ============================================
        public async Task<CreatePaymentResult> CreateAsync(
            CreatePaymentDto dto,
            int userId)
        {
            // 1. Kiem tra du lieu dau vao
            if (dto.InvoiceId <= 0 ||
                userId <= 0 ||
                (dto.PaymentMethod != CashMethod &&
                 dto.PaymentMethod != QrMethod))
            {
                return new CreatePaymentResult
                {
                    Status = CreatePaymentStatus.InvalidInput
                };
            }

            // 2. Transaction han che tao thanh toan trung
            await using var transaction =
                await _context.Database.BeginTransactionAsync(
                    IsolationLevel.Serializable);

            // 3. Tim hoa don thuoc Customer dang dang nhap
            var invoice = await _context.Invoice
                .AsNoTracking()
                .FirstOrDefaultAsync(i =>
                    i.InvoiceId == dto.InvoiceId &&
                    i.Customer.UserId == userId);

            if (invoice == null)
            {
                return new CreatePaymentResult
                {
                    Status = CreatePaymentStatus.InvoiceNotFound
                };
            }

            // 4. Kiem tra hoa don da thanh toan hay chua
            if (invoice.PaidAt != null)
            {
                return new CreatePaymentResult
                {
                    Status = CreatePaymentStatus.AlreadyPaid
                };
            }

            // 5. Lay so tien tu database, khong lay tu client
            if (invoice.TotalAmount <= 0)
            {
                return new CreatePaymentResult
                {
                    Status = CreatePaymentStatus.InvalidAmount
                };
            }

            // 6. Kiem tra yeu cau thanh toan da ton tai
            bool exists = await _context.Payment
                .AnyAsync(p => p.InvoiceId == invoice.InvoiceId);

            if (exists)
            {
                return new CreatePaymentResult
                {
                    Status = CreatePaymentStatus.PaymentAlreadyExists
                };
            }

            // 7. Tao ban ghi Payment
            var now = DateTime.UtcNow;

            var payment = new Payment
            {
                InvoiceId = invoice.InvoiceId,
                PaymentMethod = dto.PaymentMethod,
                Amount = invoice.TotalAmount,
                Status = PendingStatus,
                CreatedAt = now
            };

            // 8. Tao ban ghi giao dich dang cho xac nhan
            payment.PaymentTransaction.Add(
                new PaymentTransaction
                {
                    TransactionCode = null,
                    Status = PendingStatus,
                    Message = "Cho xac nhan thanh toan",
                    CreatedAt = now
                });

            // 9. Luu Payment va PaymentTransaction
            _context.Payment.Add(payment);

            await _context.SaveChangesAsync();

            await transaction.CommitAsync();

            // 10. Tra ket qua
            return new CreatePaymentResult
            {
                Status = CreatePaymentStatus.Success,
                PaymentId = payment.PaymentId,
                InvoiceId = payment.InvoiceId,
                Amount = payment.Amount,
                PaymentMethod = payment.PaymentMethod,
                PaymentStatus = payment.Status
            };
        }

        // ============================================
        // X15 - XEM THONG TIN THANH TOAN
        // ============================================
        public async Task<GetPaymentResult> GetByIdAsync(
            int paymentId,
            int userId,
            int roleType)
        {
            // 1. Kiem tra du lieu dau vao
            if (paymentId <= 0 || userId <= 0)
            {
                return new GetPaymentResult
                {
                    Status = GetPaymentStatus.NotFound
                };
            }

            // 2. Chi Customer va Manager duoc xem
            if (roleType != 1 && roleType != 2)
            {
                return new GetPaymentResult
                {
                    Status = GetPaymentStatus.NotFound
                };
            }

            // 3. Tim Payment va kiem tra quyen so huu
            var payment = await _context.Payment
                .AsNoTracking()
                .Include(p => p.Invoice)
                .Include(p => p.PaymentTransaction)
                .Where(p =>
                    p.PaymentId == paymentId &&
                    (
                        // Customer: thanh toan thuoc hoa don cua minh
                        (roleType == 1 &&
                         p.Invoice.Customer.UserId == userId)

                        ||

                        // Manager: thanh toan cua Shop minh quan ly
                        (roleType == 2 &&
                         _context.ShopMember.Any(sm =>
                             sm.ShopId == p.Invoice.ShopId &&
                             sm.Manager.UserId == userId &&
                             sm.Status == FixNear.Domain.Enums.ShopMemberStatus.Active &&
                             sm.LeftAt == null &&
                             (sm.ShopRole == FixNear.Domain.Enums.ShopRole.Owner ||
                              sm.ShopRole == FixNear.Domain.Enums.ShopRole.Manager)))
                    ))
                .FirstOrDefaultAsync();

            // 4. Khong tim thay hoac khong co quyen
            if (payment == null)
            {
                return new GetPaymentResult
                {
                    Status = GetPaymentStatus.NotFound
                };
            }

            // 5. Chuyen Payment sang Response DTO
            var response = new PaymentResponseDto
            {
                PaymentId = payment.PaymentId,
                InvoiceId = payment.InvoiceId,
                InvoiceNumber = payment.Invoice.InvoiceNumber,

                PaymentMethod = payment.PaymentMethod,
                Amount = payment.Amount,
                Status = payment.Status,

                PaidAt = payment.PaidAt,
                CreatedAt = payment.CreatedAt,
                UpdatedAt = payment.UpdatedAt,

                Transactions = payment.PaymentTransaction
                    .OrderBy(t => t.CreatedAt)
                    .ThenBy(t => t.PaymentTransactionId)
                    .Select(t => new PaymentTransactionResponseDto
                    {
                        PaymentTransactionId =
                            t.PaymentTransactionId,

                        TransactionCode = t.TransactionCode,

                        Status = t.Status,

                        Message = t.Message,

                        CreatedAt = t.CreatedAt
                    })
                    .ToList()
            };

            // 6. Tra ket qua
            return new GetPaymentResult
            {
                Status = GetPaymentStatus.Success,
                Data = response
            };
        }
        // ============================================
        // TECHNICIAN - XEM THANH TOAN THEO CONG VIEC
        // ============================================

        public async Task<GetPaymentResult>
            GetByRepairRequestForTechnicianAsync(
                int repairRequestId,
                int userId)
        {
            // 1. Kiem tra du lieu dau vao
            if (repairRequestId <= 0 || userId <= 0)
            {
                return new GetPaymentResult
                {
                    Status = GetPaymentStatus.NotFound
                };
            }

            // 2. Tim thanh toan va kiem tra quyen Technician
            var payment = await _context.Payment
                .AsNoTracking()
                .Include(p => p.Invoice)
                .Include(p => p.PaymentTransaction)
                .Where(p =>
                    p.Invoice.RepairRequestId == repairRequestId &&
                    _context.Set<FixNear.Domain.Models.Repairs.RepairAssignment>()
                        .Any(a =>
                            a.RepairRequestId == p.Invoice.RepairRequestId &&
                            a.Technician.UserId == userId &&
                            a.AssignmentStatus == 2))
                .FirstOrDefaultAsync();

            // 3. Khong tim thay hoac khong co quyen
            if (payment == null)
            {
                return new GetPaymentResult
                {
                    Status = GetPaymentStatus.NotFound
                };
            }

            // 4. Chuyen du lieu sang DTO hien co
            var response = new PaymentResponseDto
            {
                PaymentId = payment.PaymentId,
                InvoiceId = payment.InvoiceId,
                InvoiceNumber = payment.Invoice.InvoiceNumber,


        // Manager confirmation of cash or bank transfer.
        public async Task<ConfirmPaymentResult> ConfirmAsync(int paymentId, int userId, string code, int method)
            {
                if (paymentId <= 0 || string.IsNullOrWhiteSpace(code))
                    return new ConfirmPaymentResult
                    {
                        StatusCode = 400,
                        Message = "Mã giao dịch ngân hàng không hợp lệ."
                    };

                string bankTransactionCode = code.Trim();
                if(method==3 && bankTransactionCode.StartsWith("CASH-",StringComparison.OrdinalIgnoreCase)) return new ConfirmPaymentResult
                {
                    StatusCode = 400,
                    Message = "Mã CASH- dành riêng cho thanh toán tiền mặt."
                };
                if (bankTransactionCode.Length < 5 || bankTransactionCode.Length > 100)
                    return new ConfirmPaymentResult
                    {
                        StatusCode = 400,
                        Message = "Mã giao dịch phải dài 5-100 ký tự."
                    };

                await using var tx = await _context.Database.BeginTransactionAsync(IsolationLevel.Serializable);

                var payment = await _context.Payment
                    .Include(p => p.Invoice)
                        .ThenInclude(i => i.RepairRequest)
                    .FirstOrDefaultAsync(p => p.PaymentId == paymentId);

                if (payment == null) return new ConfirmPaymentResult
                {
                    StatusCode = 404
                };

                bool manager = await _context.ShopMember.AsNoTracking().AnyAsync(sm =>
                    sm.ShopId == payment.Invoice.ShopId &&
                    sm.Manager.UserId == userId && sm.Manager.User.Status == 1 &&
                    sm.Status == ShopMemberStatus.Active && sm.LeftAt == null &&
                    (sm.ShopRole == ShopRole.Owner || sm.ShopRole == ShopRole.Manager));
                if (!manager) return new ConfirmPaymentResult
                {
                    StatusCode = 403
                };

                if (payment.PaymentMethod != method || payment.Status != 1 ||
                    payment.Invoice.PaidAt != null ||
                    payment.Amount != payment.Invoice.TotalAmount ||
                    payment.Invoice.RepairRequest.Status != (int)RepairRequestStatus.Completed ||
                    !payment.Invoice.RepairRequest.ManagerAcceptedAt.HasValue)
                    return new ConfirmPaymentResult
                    {
                        StatusCode = 409,
                        Message = "Thanh toán không ở trạng thái chờ đối soát hợp lệ."
                    };

                bool reused = await _context.PaymentTransaction.AsNoTracking().AnyAsync(t =>
                    t.TransactionCode == bankTransactionCode && t.Status == 2);
                if (reused)
                    return new ConfirmPaymentResult
                    {
                        StatusCode = 409,
                        Message = "Mã giao dịch ngân hàng đã được dùng."
                    };

                var now = DateTime.UtcNow;
                payment.Status = 2; // SUCCESS (MVP: xác nhận thủ công sau đối soát)
                payment.PaidAt = now;
                payment.UpdatedAt = now;
                payment.Invoice.Status = 2; // PAID
                payment.Invoice.PaidAt = now;
                payment.Invoice.RepairRequest.Status = (int)RepairRequestStatus.Paid;
                payment.Invoice.RepairRequest.UpdatedAt = now;

                _context.PaymentTransaction.Add(new PaymentTransaction
                {
                    PaymentId = payment.PaymentId,
                    TransactionCode = bankTransactionCode,
                    Status = 2,
                    Message = $"Owner/Manager xác nhận đã nhận {(method==1?"tiền mặt":"chuyển khoản")}: UserId={userId}",
                    CreatedAt = now
                });

                var template = await _context.NotificationTemplate.AsNoTracking()
                    .FirstAsync(t => t.TemplateCode == "PAYMENT_CONFIRMED");
                var customerId = await _context.CustomerProfile
                    .Where(c => c.CustomerId == payment.Invoice.CustomerId)
                    .Select(c => c.UserId).FirstAsync();

                var notification = new Notification
                {
                    TemplateId = template.NotificationTemplateId,
                    Title = template.Title.Replace("{InvoiceNumber}", payment.Invoice.InvoiceNumber),
                    Body = (template.BodyTemplate ?? "")
                        .Replace("{InvoiceNumber}", payment.Invoice.InvoiceNumber),
                    RefType = (int)NotificationRefType.Payment,
                    RefId = payment.PaymentId,
                    CreatedAt = now
                };
                notification.UserNotification.Add(new UserNotification
                {
                    UserId = customerId, IsRead = false, CreatedAt = now
                });
                _context.Notification.Add(notification);

                var warrantyCount = await FixNear.Features.Warranties.Services.WarrantyIssuance.Issue(_context,payment.InvoiceId,payment.Invoice.RepairRequestId,now);
                // Chỉ thông báo cho phiếu vừa phát hành trong giao dịch này.
                var newWarranties = _context.ChangeTracker.Entries<FixNear.Domain.Models.Warranties.Warranty>()
                    .Where(e => e.State == EntityState.Added && e.Entity.InvoiceId == payment.InvoiceId)
                    .Select(e => e.Entity).ToList();
                // SQL trigger tự ghi lịch sử trạng thái Repair.
                await _context.Database.ExecuteSqlInterpolatedAsync(
                    $"EXEC sys.sp_set_session_context @key=N'UserId', @value={userId}");
                try
                {
                    await _context.SaveChangesAsync();
                    foreach (var warranty in newWarranties)
                    {
                        await FixNear.Infrastructure.Security.Access.Notify(_context, new[] { customerId },
                            "Phiếu bảo hành mới", $"Đã phát hành phiếu {warranty.WarrantyCode}.",
                            (int)NotificationRefType.Warranty, warranty.WarrantyId);
                    }
                    if (newWarranties.Count > 0) await _context.SaveChangesAsync();
                    await tx.CommitAsync();
                }
                finally
                {
                    await _context.Database.ExecuteSqlRawAsync(
                        "EXEC sys.sp_set_session_context @key=N'UserId', @value=NULL");
                }

                return new ConfirmPaymentResult
                {
                    StatusCode = 200,
                    PaymentId = paymentId,
                    PaidAt = now,
                    BankTransactionCode = bankTransactionCode,
                    WarrantyCount = warrantyCount
                };
            }
    }
}
