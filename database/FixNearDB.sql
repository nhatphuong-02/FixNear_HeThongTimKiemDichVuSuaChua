/*
 FixNear V19 - 01: KHỞI TẠO CẤU TRÚC DATABASE (FRESH)
 SQL Server / SSMS | Database: FixNearDB
 Chỉ chạy khi FixNearDB chưa tồn tại. Không xóa hay ghi đè database cũ.
 Tạo bảng, khóa, ràng buộc, index, trigger, type và stored procedure.
 74 bảng, gồm bảo hành V13, ảnh đánh giá V16 và chatbot V18.
 Không chèn dữ liệu tĩnh hoặc dữ liệu mẫu. Chạy toàn bộ file trong SSMS.
 Sau khi thành công, mở cửa sổ SSMS mới và chạy DataFixNear_V19.sql.
*/
USE master;
GO
SET NOEXEC OFF;
GO
IF DB_ID(N'FixNearDB') IS NOT NULL
BEGIN
    PRINT N'DỪNG: FixNearDB đã tồn tại. Không thay đổi database hiện có.';
    SET NOEXEC ON;
END;
GO

CREATE DATABASE FixNearDB COLLATE Vietnamese_CI_AS;
GO

ALTER DATABASE FixNearDB SET READ_COMMITTED_SNAPSHOT ON;
GO

USE FixNearDB;
GO


-- 1. Province
CREATE TABLE dbo.Province (
    ProvinceId      INT IDENTITY(1,1) NOT NULL,
    ProvinceCode    NVARCHAR(20)    NOT NULL,
    ProvinceName    NVARCHAR(200)   NOT NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Province_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_Province PRIMARY KEY (ProvinceId)
);
GO

-- 2. Ward
CREATE TABLE dbo.Ward (
    WardId          INT IDENTITY(1,1) NOT NULL,
    ProvinceId      INT             NOT NULL,
    WardCode        NVARCHAR(20)    NOT NULL,
    WardName        NVARCHAR(200)   NOT NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Ward_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_Ward PRIMARY KEY (WardId),
    CONSTRAINT FK_Ward_Province FOREIGN KEY (ProvinceId) REFERENCES dbo.Province(ProvinceId)
);
GO

-- 3. User
CREATE TABLE dbo.[User] (
    UserId          INT IDENTITY(1,1) NOT NULL,
    RoleType        INT             NOT NULL,       -- 1: CUSTOMER, 2: MANAGER, 3: TECHNICIAN, 4: ADMIN
    FullName        NVARCHAR(200)   NOT NULL,
    Phone           NVARCHAR(20)    NULL,
    Email           NVARCHAR(200)   NULL,
    PasswordHash    NVARCHAR(255)   NOT NULL,
    AvatarUrl       NVARCHAR(500)   NULL,
    DateOfBirth     DATE            NULL,
    Gender          BIT             NULL,           -- 1: NAM, 0: NỮ
    Status          INT             NOT NULL CONSTRAINT DF_User_Status DEFAULT (1), -- 1: ACTIVE, 2: INACTIVE
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_User_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    LastLoginAt     DATETIME2       NULL,
    CONSTRAINT PK_User PRIMARY KEY (UserId)
);
GO

-- 3A. EmailVerification (bảng bổ sung cho xác thực email)
-- Register:
-- UserId = NULL
-- RegistrationData chứa dữ liệu đăng ký đã được bảo vệ
-- Không lưu mật khẩu thô.
--
-- ChangeEmail:
-- UserId có giá trị
-- RegistrationData = NULL
-- RegistrationType = NULL
CREATE TABLE dbo.EmailVerification (
    EmailVerificationId INT IDENTITY(1,1) NOT NULL,
    UserId              INT             NULL,
    Email               NVARCHAR(255)   NOT NULL,
    OtpHash             NVARCHAR(255)   NOT NULL,
    Purpose             INT             NOT NULL CONSTRAINT DF_EmailVerification_Purpose DEFAULT (1), -- 1: Register, 2: ChangeEmail
    RegistrationType    INT NULL, --1: Customer, 2: Shop, 3: Technician
    RegistrationData    NVARCHAR(MAX)   NULL,
    ExpiresAt           DATETIME2       NOT NULL,
    FailedAttempts      INT             NOT NULL CONSTRAINT DF_EmailVerification_FailedAttempts DEFAULT (0),
    CreatedAt           DATETIME2       NOT NULL CONSTRAINT DF_EmailVerification_CreatedAt DEFAULT SYSUTCDATETIME(),
    VerifiedAt          DATETIME2       NULL,
    IsUsed              BIT             NOT NULL CONSTRAINT DF_EmailVerification_IsUsed DEFAULT (0),
    CONSTRAINT PK_EmailVerification PRIMARY KEY (EmailVerificationId),
    CONSTRAINT FK_EmailVerification_User FOREIGN KEY (UserId)
        REFERENCES dbo.[User](UserId) ON DELETE NO ACTION,
    CONSTRAINT CK_EmailVerification_Purpose CHECK (Purpose IN (1, 2, 3, 4)),
    CONSTRAINT CK_EmailVerification_FailedAttempts CHECK (FailedAttempts >= 0),
    CONSTRAINT CK_EmailVerification_ExpiresAt CHECK (ExpiresAt > CreatedAt)
);
GO

CREATE INDEX IX_EmailVerification_Email ON dbo.EmailVerification(Email);
CREATE INDEX IX_EmailVerification_ExpiresAt ON dbo.EmailVerification(ExpiresAt);
CREATE INDEX IX_EmailVerification_UserId ON dbo.EmailVerification(UserId);
GO

-- 4. CustomerProfile
CREATE TABLE dbo.CustomerProfile (
    CustomerId       INT IDENTITY(1,1) NOT NULL,
    UserId           INT            NOT NULL,
    DefaultAddressId INT            NULL,
    CreatedAt        DATETIME2      NOT NULL CONSTRAINT DF_CustomerProfile_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt        DATETIME2      NULL,
    CONSTRAINT PK_CustomerProfile PRIMARY KEY (CustomerId),
    CONSTRAINT FK_CustomerProfile_User FOREIGN KEY (UserId) REFERENCES dbo.[User](UserId)
);
GO

-- 5. ManagerProfile
CREATE TABLE dbo.ManagerProfile (
    ManagerId       INT IDENTITY(1,1) NOT NULL,
    UserId          INT             NOT NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ManagerProfile_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    IsPartner       BIT             NOT NULL CONSTRAINT DF_ManagerProfile_IsPartner DEFAULT (0),
    CONSTRAINT PK_ManagerProfile PRIMARY KEY (ManagerId),
    CONSTRAINT FK_ManagerProfile_User FOREIGN KEY (UserId) REFERENCES dbo.[User](UserId)
);
GO

-- 6. TechnicianProfile
CREATE TABLE dbo.TechnicianProfile (
    TechnicianId    INT IDENTITY(1,1) NOT NULL,
    UserId          INT             NOT NULL,
    ExperienceYears INT             NULL,
    Introduction    NVARCHAR(1000)  NULL,
    TechnicianStatus INT            NOT NULL CONSTRAINT DF_TechnicianProfile_Status DEFAULT (1), -- 1: AVAILABLE
    RatingAverage   DECIMAL(3,2)    NOT NULL CONSTRAINT DF_TechnicianProfile_Rating DEFAULT (0),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_TechnicianProfile_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    IsVerified      BIT             NOT NULL CONSTRAINT DF_TechnicianProfile_IsVerified DEFAULT (0),
    CONSTRAINT PK_TechnicianProfile PRIMARY KEY (TechnicianId),
    CONSTRAINT FK_TechnicianProfile_User FOREIGN KEY (UserId) REFERENCES dbo.[User](UserId)
);
GO

-- 7. Address
CREATE TABLE dbo.Address (
    AddressId               INT IDENTITY(1,1) NOT NULL,
    OwnerType               INT            NOT NULL, -- 1: CUSTOMER, 2: SHOP
    CustomerId              INT            NULL,
    ProvinceId              INT            NOT NULL,
    WardId                  INT            NOT NULL,
    AddressLine             NVARCHAR(500)  NOT NULL,
    RecipientName           NVARCHAR(200)  NULL,
    RecipientPhone          NVARCHAR(20)   NULL,
    IsLocked                BIT            NOT NULL CONSTRAINT DF_Address_IsLocked DEFAULT (0),
    SupersededByAddressId   INT            NULL,
    CreatedAt               DATETIME2      NOT NULL CONSTRAINT DF_Address_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_Address PRIMARY KEY (AddressId),
    CONSTRAINT FK_Address_Customer FOREIGN KEY (CustomerId) REFERENCES dbo.CustomerProfile(CustomerId),
    CONSTRAINT FK_Address_Province FOREIGN KEY (ProvinceId) REFERENCES dbo.Province(ProvinceId),
    CONSTRAINT FK_Address_Ward FOREIGN KEY (WardId) REFERENCES dbo.Ward(WardId),
    CONSTRAINT FK_Address_Superseded FOREIGN KEY (SupersededByAddressId) REFERENCES dbo.Address(AddressId)
);
GO

-- 8. Location
CREATE TABLE dbo.Location (
    LocationId      INT IDENTITY(1,1) NOT NULL,
    AddressId       INT             NOT NULL,
    Latitude        DECIMAL(9,6)    NOT NULL,
    Longitude       DECIMAL(9,6)    NOT NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Location_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_Location PRIMARY KEY (LocationId),
    CONSTRAINT FK_Location_Address FOREIGN KEY (AddressId) REFERENCES dbo.Address(AddressId)
);
GO

-- 9. Shop
CREATE TABLE dbo.Shop (
    ShopId          INT IDENTITY(1,1) NOT NULL,
    ManagerId       INT             NOT NULL,
    AddressId       INT             NOT NULL,
    ShopName        NVARCHAR(200)   NOT NULL,
    Description     NVARCHAR(2000)  NULL,
    Phone           NVARCHAR(20)    NULL,
    Email           NVARCHAR(200)   NULL,
    LogoUrl         NVARCHAR(500)   NULL,
    TaxCode         NVARCHAR(50)    NULL,
    BankBin         NVARCHAR(20)    NULL,      -- BIN ngân hàng do Shop cấu hình
    BankAccountNo   NVARCHAR(50)    NULL,
    BankAccountName NVARCHAR(200)   NULL,
    RatingAverage   DECIMAL(3,2)    NOT NULL CONSTRAINT DF_Shop_Rating DEFAULT (0),
    Status          INT             NOT NULL CONSTRAINT DF_Shop_Status DEFAULT (4), -- 1: Active, 2: Inactive, 3: Suspended, 4: Pending, 5: Closing, 6: Closed
    IsVerified      BIT             NOT NULL CONSTRAINT DF_Shop_IsVerified DEFAULT (0),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Shop_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_Shop PRIMARY KEY (ShopId),
    CONSTRAINT FK_Shop_Manager FOREIGN KEY (ManagerId) REFERENCES dbo.ManagerProfile(ManagerId),
    CONSTRAINT FK_Shop_Address FOREIGN KEY (AddressId) REFERENCES dbo.Address(AddressId)
);
GO

-- 10. ShopMember
-- Owner / Manager / Staff của Shop. Shop.ManagerId vẫn được giữ làm legacy
-- trong giai đoạn chuyển đổi; ManagerId trong ShopMember là nguồn quản lý thành viên.
CREATE TABLE dbo.ShopMember (
    ShopMemberId    INT IDENTITY(1,1) NOT NULL,
    ShopId          INT             NOT NULL,
    ManagerId       INT             NOT NULL,
    ShopRole        INT             NOT NULL, -- 1: Owner, 2: Manager, 3: Staff
    JoinedAt        DATETIME2       NOT NULL CONSTRAINT DF_ShopMember_JoinedAt DEFAULT SYSUTCDATETIME(),
    LeftAt          DATETIME2       NULL,
    Status          INT             NOT NULL CONSTRAINT DF_ShopMember_Status DEFAULT (1), -- 1: Active, 2: Inactive, 3: Suspended
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ShopMember_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_ShopMember PRIMARY KEY (ShopMemberId),
    CONSTRAINT FK_ShopMember_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId),
    CONSTRAINT FK_ShopMember_ManagerProfile FOREIGN KEY (ManagerId) REFERENCES dbo.ManagerProfile(ManagerId),
    CONSTRAINT CK_ShopMember_ShopRole CHECK (ShopRole IN (1, 2, 3)),
    CONSTRAINT CK_ShopMember_Status CHECK (Status IN (1, 2, 3)),
    CONSTRAINT CK_ShopMember_Date CHECK (LeftAt IS NULL OR LeftAt >= JoinedAt)
);
GO

-- 11. ShopImage
CREATE TABLE dbo.ShopImage (
    ShopImageId     INT IDENTITY(1,1) NOT NULL,
    ShopId          INT             NOT NULL,
    ImageUrl        NVARCHAR(500)   NOT NULL,
    Caption         NVARCHAR(200)   NULL,
    IsPrimary       BIT             NOT NULL CONSTRAINT DF_ShopImage_IsPrimary DEFAULT (0),
    DisplayOrder    INT             NOT NULL CONSTRAINT DF_ShopImage_DisplayOrder DEFAULT (0),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ShopImage_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_ShopImage PRIMARY KEY (ShopImageId),
    CONSTRAINT FK_ShopImage_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId) ON DELETE CASCADE
);
GO

-- 12. ServiceCategory
CREATE TABLE dbo.ServiceCategory (
    ServiceCategoryId INT IDENTITY(1,1) NOT NULL,
    CategoryName    NVARCHAR(200)   NOT NULL,
    Description     NVARCHAR(500)   NULL,
    IsActive        BIT             NOT NULL CONSTRAINT DF_ServiceCategory_IsActive DEFAULT (1),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ServiceCategory_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_ServiceCategory PRIMARY KEY (ServiceCategoryId)
);
GO

-- 13. Service
CREATE TABLE dbo.Service (
    ServiceId       INT IDENTITY(1,1) NOT NULL,
    CategoryId      INT             NOT NULL,
    ServiceName     NVARCHAR(200)   NOT NULL,
    Description     NVARCHAR(1000)  NULL,
    IsActive        BIT             NOT NULL CONSTRAINT DF_Service_IsActive DEFAULT (1),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Service_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_Service PRIMARY KEY (ServiceId),
    CONSTRAINT FK_Service_Category FOREIGN KEY (CategoryId) REFERENCES dbo.ServiceCategory(ServiceCategoryId)
);
GO

-- 14. ShopService
CREATE TABLE dbo.ShopService (
    ShopServiceId   INT IDENTITY(1,1) NOT NULL,
    ShopId          INT             NOT NULL,
    ServiceId       INT             NOT NULL,
    Description     NVARCHAR(1000)  NULL,
    IsActive        BIT             NOT NULL CONSTRAINT DF_ShopService_IsActive DEFAULT (1),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ShopService_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_ShopService PRIMARY KEY (ShopServiceId),
    CONSTRAINT FK_ShopService_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId),
    CONSTRAINT FK_ShopService_Service FOREIGN KEY (ServiceId) REFERENCES dbo.Service(ServiceId)
);
GO

-- 15. ServicePrice
CREATE TABLE dbo.ServicePrice (
    ServicePriceId  INT IDENTITY(1,1) NOT NULL,
    ShopServiceId   INT             NOT NULL,
    Price           DECIMAL(18,2)   NOT NULL,
    MinPrice        DECIMAL(18,2)   NULL,
    MaxPrice        DECIMAL(18,2)   NULL,
    PriceUnit       NVARCHAR(50)    NULL,
    EffectiveFrom   DATETIME2       NOT NULL CONSTRAINT DF_ServicePrice_EffectiveFrom DEFAULT SYSUTCDATETIME(),
    EffectiveTo     DATETIME2       NULL,
    IsActive        BIT             NOT NULL CONSTRAINT DF_ServicePrice_IsActive DEFAULT (1),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ServicePrice_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_ServicePrice PRIMARY KEY (ServicePriceId),
    CONSTRAINT FK_ServicePrice_ShopService FOREIGN KEY (ShopServiceId) REFERENCES dbo.ShopService(ShopServiceId)
);
GO

-- 16. TechnicianSpecialization
CREATE TABLE dbo.TechnicianSpecialization (
    TechnicianSpecializationId INT IDENTITY(1,1) NOT NULL,
    TechnicianId    INT             NOT NULL,
    ServiceId       INT             NOT NULL,
    Note            NVARCHAR(500)   NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_TechSpec_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_TechnicianSpecialization PRIMARY KEY (TechnicianSpecializationId),
    CONSTRAINT FK_TechSpec_Technician FOREIGN KEY (TechnicianId) REFERENCES dbo.TechnicianProfile(TechnicianId),
    CONSTRAINT FK_TechSpec_Service FOREIGN KEY (ServiceId) REFERENCES dbo.Service(ServiceId)
);
GO

-- 17. TechnicianShop
CREATE TABLE dbo.TechnicianShop (
    TechnicianShopId INT IDENTITY(1,1) NOT NULL,
    TechnicianId    INT             NOT NULL,
    ShopId          INT             NOT NULL,
    JoinedAt        DATETIME2       NOT NULL CONSTRAINT DF_TechnicianShop_JoinedAt DEFAULT SYSUTCDATETIME(),
    LeftAt          DATETIME2       NULL,
    Status          INT             NOT NULL CONSTRAINT DF_TechnicianShop_Status DEFAULT (1),
    IsPrimary       BIT             NOT NULL CONSTRAINT DF_TechnicianShop_IsPrimary DEFAULT (0),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_TechnicianShop_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_TechnicianShop PRIMARY KEY (TechnicianShopId),
    CONSTRAINT FK_TechnicianShop_Technician FOREIGN KEY (TechnicianId) REFERENCES dbo.TechnicianProfile(TechnicianId),
    CONSTRAINT FK_TechnicianShop_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId),
    CONSTRAINT CK_TechnicianShop_Status CHECK (Status IN (1, 2)), -- 1: Active, 2: Inactive
    CONSTRAINT CK_TechnicianShop_Date CHECK (LeftAt IS NULL OR LeftAt >= JoinedAt)
);
GO

CREATE TABLE dbo.TechnicianShopInvitation
(
    InvitationId INT IDENTITY(1,1) NOT NULL,
    ShopId INT NOT NULL,
    TechnicianId INT NULL,
    Email NVARCHAR(256) NOT NULL,
    InvitedBy INT NOT NULL,
    TokenHash NVARCHAR(256) NULL,
    Status INT NOT NULL  CONSTRAINT DF_TechnicianShopInvitation_Status DEFAULT (1),
    ExpiresAt DATETIME2 NOT NULL,
    RespondedAt DATETIME2 NULL,
    CreatedAt DATETIME2 NOT NULL CONSTRAINT DF_TechnicianShopInvitation_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_TechnicianShopInvitation PRIMARY KEY (InvitationId),
    CONSTRAINT FK_TechnicianShopInvitation_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId),
    CONSTRAINT FK_TechnicianShopInvitation_Technician FOREIGN KEY (TechnicianId) REFERENCES dbo.TechnicianProfile(TechnicianId),
    CONSTRAINT FK_TechnicianShopInvitation_Manager FOREIGN KEY (InvitedBy) REFERENCES dbo.ManagerProfile(ManagerId),
    CONSTRAINT CK_TechnicianShopInvitation_Status CHECK (Status IN (1, 2, 3, 4, 5)),
    CONSTRAINT CK_TechnicianShopInvitation_ExpiresAt CHECK (ExpiresAt > CreatedAt)
);
GO

CREATE INDEX IX_TechnicianShopInvitation_ShopId
ON dbo.TechnicianShopInvitation(ShopId);
GO

CREATE INDEX IX_TechnicianShopInvitation_TechnicianId
ON dbo.TechnicianShopInvitation(TechnicianId);
GO

CREATE INDEX IX_TechnicianShopInvitation_Email
ON dbo.TechnicianShopInvitation(Email);
GO
-- 18. RepairItem
CREATE TABLE dbo.RepairItem (
    RepairItemId    INT IDENTITY(1,1) NOT NULL,
    ItemCode        NVARCHAR(50)    NOT NULL,
    ItemName        NVARCHAR(200)   NOT NULL,
    Description     NVARCHAR(1000)  NULL,
    DefaultPrice    DECIMAL(18,2)   NOT NULL CONSTRAINT DF_RepairItem_DefaultPrice DEFAULT (0),
    Unit            NVARCHAR(50)    NULL,
    IsActive        BIT             NOT NULL CONSTRAINT DF_RepairItem_IsActive DEFAULT (1),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RepairItem_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_RepairItem PRIMARY KEY (RepairItemId)
);
GO

-- 19. RepairPart
CREATE TABLE dbo.RepairPart (
    RepairPartId    INT IDENTITY(1,1) NOT NULL,
    PartCode        NVARCHAR(50)    NOT NULL,
    PartName        NVARCHAR(200)   NOT NULL,
    Description     NVARCHAR(1000)  NULL,
    Unit            NVARCHAR(50)    NULL,
    CurrentPrice    DECIMAL(18,2)   NOT NULL CONSTRAINT DF_RepairPart_CurrentPrice DEFAULT (0),
    IsActive        BIT             NOT NULL CONSTRAINT DF_RepairPart_IsActive DEFAULT (1),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RepairPart_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_RepairPart PRIMARY KEY (RepairPartId)
);
GO

-- Bảng giá công sửa chữa riêng theo Shop (catalog gốc: RepairItem)
CREATE TABLE dbo.ShopRepairItem (
    ShopRepairItemId INT IDENTITY(1,1) NOT NULL,
    ShopId INT NOT NULL,
    RepairItemId INT NOT NULL,
    Price DECIMAL(18,2) NOT NULL,
    IsActive BIT NOT NULL CONSTRAINT DF_ShopRepairItem_IsActive DEFAULT (1),
    CreatedAt DATETIME2 NOT NULL CONSTRAINT DF_ShopRepairItem_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt DATETIME2 NULL,
    CONSTRAINT PK_ShopRepairItem PRIMARY KEY (ShopRepairItemId),
    CONSTRAINT UQ_ShopRepairItem_Shop_Item UNIQUE (ShopId, RepairItemId),
    CONSTRAINT FK_ShopRepairItem_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId),
    CONSTRAINT FK_ShopRepairItem_RepairItem FOREIGN KEY (RepairItemId) REFERENCES dbo.RepairItem(RepairItemId),
    CONSTRAINT CK_ShopRepairItem_Price CHECK (Price >= 0)
);
GO

-- Bảng giá linh kiện/vật tư riêng theo Shop (catalog gốc: RepairPart)
CREATE TABLE dbo.ShopRepairPart (
    ShopRepairPartId INT IDENTITY(1,1) NOT NULL,
    ShopId INT NOT NULL,
    RepairPartId INT NOT NULL,
    Price DECIMAL(18,2) NOT NULL,
    IsActive BIT NOT NULL CONSTRAINT DF_ShopRepairPart_IsActive DEFAULT (1),
    CreatedAt DATETIME2 NOT NULL CONSTRAINT DF_ShopRepairPart_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt DATETIME2 NULL,
    CONSTRAINT PK_ShopRepairPart PRIMARY KEY (ShopRepairPartId),
    CONSTRAINT UQ_ShopRepairPart_Shop_Part UNIQUE (ShopId, RepairPartId),
    CONSTRAINT FK_ShopRepairPart_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId),
    CONSTRAINT FK_ShopRepairPart_RepairPart FOREIGN KEY (RepairPartId) REFERENCES dbo.RepairPart(RepairPartId),
    CONSTRAINT CK_ShopRepairPart_Price CHECK (Price >= 0)
);
GO

-- 20. RepairRequest
CREATE TABLE dbo.RepairRequest (
    RepairRequestId INT IDENTITY(1,1) NOT NULL,
    CustomerId      INT             NOT NULL,
    ShopId          INT             NOT NULL,
    AddressId       INT             NULL,           -- NULL khi RepairMethod = 2 (tại shop)
    RepairMethod    INT             NOT NULL CONSTRAINT DF_RepairRequest_Method DEFAULT (1), -- 1: AtHome, 2: AtShop
    Description     NVARCHAR(2000)  NULL,
    PreferredDate   DATE            NULL,
    PreferredTimeFrom TIME          NULL,
    PreferredTimeTo TIME            NULL,
    Status          INT             NOT NULL CONSTRAINT DF_RepairRequest_Status DEFAULT (1), -- 1: PENDING
    Priority        INT             NOT NULL CONSTRAINT DF_RepairRequest_Priority DEFAULT (2), -- 2: NORMAL
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RepairRequest_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CompletedAt     DATETIME2       NULL,
    ManagerAcceptedAt DATETIME2     NULL,
    ManagerAcceptedByUserId INT     NULL,
    CancelledAt     DATETIME2       NULL,
    CONSTRAINT PK_RepairRequest PRIMARY KEY (RepairRequestId),
    CONSTRAINT FK_RepairRequest_Customer FOREIGN KEY (CustomerId) REFERENCES dbo.CustomerProfile(CustomerId),
    CONSTRAINT FK_RepairRequest_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId),
    CONSTRAINT FK_RepairRequest_ManagerAcceptedByUser FOREIGN KEY (ManagerAcceptedByUserId) REFERENCES dbo.[User](UserId)
);
GO

-- 21. RepairRequestImage
CREATE TABLE dbo.RepairRequestImage (
    RepairRequestImageId INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    ImageUrl        NVARCHAR(500)   NOT NULL,
    Caption         NVARCHAR(200)   NULL,
    DisplayOrder    INT             NOT NULL CONSTRAINT DF_RepairRequestImage_DisplayOrder DEFAULT (0),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RepairRequestImage_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_RepairRequestImage PRIMARY KEY (RepairRequestImageId),
    CONSTRAINT FK_RepairRequestImage_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId) ON DELETE CASCADE
);
GO

-- 22. RepairRequestService
CREATE TABLE dbo.RepairRequestService (
    RepairRequestServiceId INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    ServiceId       INT             NOT NULL,
    Description     NVARCHAR(500)   NULL,
    Note            NVARCHAR(500)   NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RepairRequestService_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_RepairRequestService PRIMARY KEY (RepairRequestServiceId),
    CONSTRAINT FK_RepairRequestService_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId) ON DELETE CASCADE,
    CONSTRAINT FK_RepairRequestService_Service FOREIGN KEY (ServiceId) REFERENCES dbo.Service(ServiceId)
);
GO

-- 23. RepairRequestStatusHistory
CREATE TABLE dbo.RepairRequestStatusHistory (
    HistoryId       INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    OldStatus       INT             NULL,
    NewStatus       INT             NOT NULL,
    ChangedByUserId INT             NULL,
    Reason          NVARCHAR(500)   NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RRStatusHistory_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_RepairRequestStatusHistory PRIMARY KEY (HistoryId),
    CONSTRAINT FK_RRStatusHistory_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_RRStatusHistory_User FOREIGN KEY (ChangedByUserId) REFERENCES dbo.[User](UserId)
);
GO

-- 24. RepairAssignment
CREATE TABLE dbo.RepairAssignment (
    RepairAssignmentId INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    TechnicianId    INT             NOT NULL,
    AssignedByUserId INT            NULL,
    AssignmentStatus INT            NOT NULL CONSTRAINT DF_RepairAssignment_Status DEFAULT (1), -- 1: OFFERED
    AssignedAt      DATETIME2       NOT NULL CONSTRAINT DF_RepairAssignment_AssignedAt DEFAULT SYSUTCDATETIME(),
    RespondedAt     DATETIME2       NULL,
    RejectionReason NVARCHAR(500)   NULL,
    Note            NVARCHAR(500)   NULL,
    CONSTRAINT PK_RepairAssignment PRIMARY KEY (RepairAssignmentId),
    CONSTRAINT FK_RepairAssignment_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_RepairAssignment_Technician FOREIGN KEY (TechnicianId) REFERENCES dbo.TechnicianProfile(TechnicianId),
    CONSTRAINT FK_RepairAssignment_AssignedBy FOREIGN KEY (AssignedByUserId) REFERENCES dbo.[User](UserId)
);
GO

-- 25. RepairSchedule
CREATE TABLE dbo.RepairSchedule (
    RepairScheduleId INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    TechnicianId    INT             NOT NULL,
    StartTime       DATETIME2       NOT NULL,
    EndTime         DATETIME2       NOT NULL,
    Status          INT             NOT NULL CONSTRAINT DF_RepairSchedule_Status DEFAULT (1), -- 1: CONFIRMED
    CustomerConfirmedAt DATETIME2 NULL, -- NULL: đề xuất chờ Customer; khác NULL: đã chốt
    IsCurrent       BIT             NOT NULL CONSTRAINT DF_RepairSchedule_IsCurrent DEFAULT (1),
    CreatedByUserId INT             NULL,
    CancelledAt     DATETIME2       NULL,
    CancelReason    NVARCHAR(500)   NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RepairSchedule_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_RepairSchedule PRIMARY KEY (RepairScheduleId),
    CONSTRAINT FK_RepairSchedule_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_RepairSchedule_Technician FOREIGN KEY (TechnicianId) REFERENCES dbo.TechnicianProfile(TechnicianId),
    CONSTRAINT FK_RepairSchedule_CreatedBy FOREIGN KEY (CreatedByUserId) REFERENCES dbo.[User](UserId)
);
GO

-- 26. Quote
CREATE TABLE dbo.Quote (
    QuoteId         INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    TechnicianId    INT             NOT NULL,
    QuoteNumber     NVARCHAR(50)    NOT NULL,
    TotalAmount     DECIMAL(18,2)   NOT NULL CONSTRAINT DF_Quote_TotalAmount DEFAULT (0),
    Status          INT             NOT NULL CONSTRAINT DF_Quote_Status DEFAULT (1), -- 1: DRAFT
    IsSupplemental  BIT             NOT NULL CONSTRAINT DF_Quote_IsSupplemental DEFAULT (0),
    CustomerResponse INT            NULL,
    CustomerResponseAt DATETIME2    NULL,
    ValidUntil      DATETIME2       NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Quote_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_Quote PRIMARY KEY (QuoteId),
    CONSTRAINT FK_Quote_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_Quote_Technician FOREIGN KEY (TechnicianId) REFERENCES dbo.TechnicianProfile(TechnicianId)
);
GO

-- 27. QuoteDetail
CREATE TABLE dbo.QuoteDetail (
    QuoteDetailId   INT IDENTITY(1,1) NOT NULL,
    QuoteId         INT             NOT NULL,
    ItemType        INT             NOT NULL, -- 1: SERVICE, 2: REPAIR_ITEM, 3: REPAIR_PART
    ServiceRefId    INT             NULL,
    RepairItemRefId INT             NULL,
    RepairPartRefId INT             NULL,
    Description     NVARCHAR(500)   NULL,
    Quantity        DECIMAL(18,2)   NOT NULL,
    UnitPrice       DECIMAL(18,2)   NOT NULL,
    Amount          AS CAST(Quantity * UnitPrice AS DECIMAL(18,2)) PERSISTED NOT NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_QuoteDetail_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_QuoteDetail PRIMARY KEY (QuoteDetailId),
    CONSTRAINT FK_QuoteDetail_Quote FOREIGN KEY (QuoteId) REFERENCES dbo.Quote(QuoteId) ON DELETE CASCADE,
    CONSTRAINT FK_QuoteDetail_Service FOREIGN KEY (ServiceRefId) REFERENCES dbo.Service(ServiceId),
    CONSTRAINT FK_QuoteDetail_RepairItem FOREIGN KEY (RepairItemRefId) REFERENCES dbo.RepairItem(RepairItemId),
    CONSTRAINT FK_QuoteDetail_RepairPart FOREIGN KEY (RepairPartRefId) REFERENCES dbo.RepairPart(RepairPartId)
);
GO

-- 28. QuoteHistory
CREATE TABLE dbo.QuoteHistory (
    QuoteHistoryId  INT IDENTITY(1,1) NOT NULL,
    QuoteId         INT             NOT NULL,
    ChangedByUserId INT             NULL,
    OldStatus       INT             NULL,
    NewStatus       INT             NULL,
    ChangeNote      NVARCHAR(500)   NULL,
    SnapshotTotalAmount DECIMAL(18,2) NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_QuoteHistory_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_QuoteHistory PRIMARY KEY (QuoteHistoryId),
    CONSTRAINT FK_QuoteHistory_Quote FOREIGN KEY (QuoteId) REFERENCES dbo.Quote(QuoteId),
    CONSTRAINT FK_QuoteHistory_User FOREIGN KEY (ChangedByUserId) REFERENCES dbo.[User](UserId)
);
GO

-- 29. RepairPartUsage
CREATE TABLE dbo.RepairPartUsage (
    RepairPartUsageId INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    RepairPartId    INT             NOT NULL,
    Quantity        DECIMAL(18,2)   NOT NULL,
    UnitPriceAtUsage DECIMAL(18,2)  NOT NULL,
    Amount          AS CAST(Quantity * UnitPriceAtUsage AS DECIMAL(18,2)) PERSISTED NOT NULL,
    Note            NVARCHAR(500)   NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RepairPartUsage_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_RepairPartUsage PRIMARY KEY (RepairPartUsageId),
    CONSTRAINT FK_RepairPartUsage_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_RepairPartUsage_Part FOREIGN KEY (RepairPartId) REFERENCES dbo.RepairPart(RepairPartId)
);
GO

-- 30. RepairReport
CREATE TABLE dbo.RepairReport (
    RepairReportId  INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    TechnicianId    INT             NOT NULL,
    Diagnosis       NVARCHAR(2000)  NULL,
    WorkDescription NVARCHAR(2000)  NULL,
    Result          NVARCHAR(1000)  NULL,
    Recommendation  NVARCHAR(1000)  NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_RepairReport_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_RepairReport PRIMARY KEY (RepairReportId),
    CONSTRAINT FK_RepairReport_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_RepairReport_Technician FOREIGN KEY (TechnicianId) REFERENCES dbo.TechnicianProfile(TechnicianId)
);
GO

-- 31. Invoice
CREATE TABLE dbo.Invoice (
    InvoiceId       INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    InvoiceNumber   NVARCHAR(50)    NOT NULL,
    CustomerId      INT             NOT NULL,
    ShopId          INT             NOT NULL,
    TotalAmount     DECIMAL(18,2)   NOT NULL CONSTRAINT DF_Invoice_TotalAmount DEFAULT (0),
    Status          INT             NOT NULL CONSTRAINT DF_Invoice_Status DEFAULT (1), -- 1: UNPAID
    IssuedAt        DATETIME2       NOT NULL CONSTRAINT DF_Invoice_IssuedAt DEFAULT SYSUTCDATETIME(),
    PaidAt          DATETIME2       NULL,
    BankBin         NVARCHAR(20)    NULL,
    BankAccountNo   NVARCHAR(50)    NULL,
    BankAccountName NVARCHAR(200)   NULL,
    PaymentReference NVARCHAR(100)  NULL,
    CONSTRAINT PK_Invoice PRIMARY KEY (InvoiceId),
    CONSTRAINT FK_Invoice_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_Invoice_Customer FOREIGN KEY (CustomerId) REFERENCES dbo.CustomerProfile(CustomerId),
    CONSTRAINT FK_Invoice_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId)
);
GO

-- 32. InvoiceDetail
CREATE TABLE dbo.InvoiceDetail (
    InvoiceDetailId INT IDENTITY(1,1) NOT NULL,
    InvoiceId       INT             NOT NULL,
    Description     NVARCHAR(500)   NOT NULL,
    Quantity        DECIMAL(18,2)   NOT NULL,
    UnitPrice       DECIMAL(18,2)   NOT NULL,
    Amount          AS CAST(Quantity * UnitPrice AS DECIMAL(18,2)) PERSISTED NOT NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_InvoiceDetail_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_InvoiceDetail PRIMARY KEY (InvoiceDetailId),
    CONSTRAINT FK_InvoiceDetail_Invoice FOREIGN KEY (InvoiceId) REFERENCES dbo.Invoice(InvoiceId) ON DELETE CASCADE
);
GO

-- 33. Payment
CREATE TABLE dbo.Payment (
    PaymentId       INT IDENTITY(1,1) NOT NULL,
    InvoiceId       INT             NOT NULL,
    PaymentMethod   INT             NOT NULL, -- 1: CASH, 2: CARD, 3: BANK_TRANSFER
    Amount          DECIMAL(18,2)   NOT NULL,
    Status          INT             NOT NULL CONSTRAINT DF_Payment_Status DEFAULT (1), -- 1: PENDING
    PaidAt          DATETIME2       NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Payment_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_Payment PRIMARY KEY (PaymentId),
    CONSTRAINT FK_Payment_Invoice FOREIGN KEY (InvoiceId) REFERENCES dbo.Invoice(InvoiceId)
);
GO

-- 34. PaymentTransaction
CREATE TABLE dbo.PaymentTransaction (
    PaymentTransactionId INT IDENTITY(1,1) NOT NULL,
    PaymentId       INT             NOT NULL,
    TransactionCode NVARCHAR(100)   NULL,
    Status          INT             NOT NULL,
    Message         NVARCHAR(500)   NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_PaymentTransaction_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_PaymentTransaction PRIMARY KEY (PaymentTransactionId),
    CONSTRAINT FK_PaymentTransaction_Payment FOREIGN KEY (PaymentId) REFERENCES dbo.Payment(PaymentId)
);
GO

-- 35. Review
CREATE TABLE dbo.Review (
    ReviewId        INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    CustomerId      INT             NOT NULL,
    ShopId          INT             NOT NULL,
    TechnicianId    INT             NULL,           -- chi co gia tri voi ReviewType=2
    ReviewType      INT             NOT NULL CONSTRAINT DF_Review_ReviewType DEFAULT (1), -- 1: Shop; 2: Technician
    Rating          INT             NOT NULL,
    Comment         NVARCHAR(2000)  NULL,
    Status          INT             NOT NULL CONSTRAINT DF_Review_Status DEFAULT (1), -- 1: PUBLISHED
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Review_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_Review PRIMARY KEY (ReviewId),
    CONSTRAINT FK_Review_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_Review_Customer FOREIGN KEY (CustomerId) REFERENCES dbo.CustomerProfile(CustomerId),
    CONSTRAINT FK_Review_Shop FOREIGN KEY (ShopId) REFERENCES dbo.Shop(ShopId),
    CONSTRAINT FK_Review_Technician FOREIGN KEY (TechnicianId) REFERENCES dbo.TechnicianProfile(TechnicianId)
);
GO

-- 36. ReviewImage
CREATE TABLE dbo.ReviewImage (
    ReviewImageId   INT IDENTITY(1,1) NOT NULL,
    ReviewId        INT             NOT NULL,
    ImageUrl        NVARCHAR(500)   NOT NULL,
    Content         VARBINARY(MAX)  NULL,
    ContentType     NVARCHAR(50)    NULL,
    DisplayOrder    INT             NOT NULL CONSTRAINT DF_ReviewImage_DisplayOrder DEFAULT (0),
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ReviewImage_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT CK_ReviewImage_UploadContent CHECK (
        (Content IS NULL AND ContentType IS NULL) OR
        (Content IS NOT NULL AND ContentType IS NOT NULL
         AND DATALENGTH(Content) BETWEEN 1 AND 3145728
         AND ContentType IN (N'image/jpeg', N'image/png', N'image/webp'))
    ),
    CONSTRAINT PK_ReviewImage PRIMARY KEY (ReviewImageId),
    CONSTRAINT FK_ReviewImage_Review FOREIGN KEY (ReviewId) REFERENCES dbo.Review(ReviewId) ON DELETE CASCADE
);
GO

-- 37. ReviewReply
CREATE TABLE dbo.ReviewReply (
    ReviewReplyId   INT IDENTITY(1,1) NOT NULL,
    ReviewId        INT             NOT NULL,
    RepliedByUserId INT             NOT NULL,
    ReplyContent    NVARCHAR(2000)  NOT NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ReviewReply_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_ReviewReply PRIMARY KEY (ReviewReplyId),
    CONSTRAINT FK_ReviewReply_Review FOREIGN KEY (ReviewId) REFERENCES dbo.Review(ReviewId) ON DELETE CASCADE,
    CONSTRAINT FK_ReviewReply_User FOREIGN KEY (RepliedByUserId) REFERENCES dbo.[User](UserId)
);
GO

-- 38. NotificationTemplate
CREATE TABLE dbo.NotificationTemplate (
    NotificationTemplateId INT IDENTITY(1,1) NOT NULL,
    TemplateCode    NVARCHAR(50)    NOT NULL,
    Title           NVARCHAR(200)   NOT NULL,
    BodyTemplate    NVARCHAR(2000)  NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_NotificationTemplate_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_NotificationTemplate PRIMARY KEY (NotificationTemplateId)
);
GO

-- 39. Notification
CREATE TABLE dbo.Notification (
    NotificationId  INT IDENTITY(1,1) NOT NULL,
    TemplateId      INT             NULL,
    Title           NVARCHAR(200)   NOT NULL,
    Body            NVARCHAR(2000)  NULL,
    RefType         INT             NULL,
    RefId           INT             NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Notification_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_Notification PRIMARY KEY (NotificationId),
    CONSTRAINT FK_Notification_Template FOREIGN KEY (TemplateId) REFERENCES dbo.NotificationTemplate(NotificationTemplateId)
);
GO

-- 40. UserNotification (người nhận thông báo)
CREATE TABLE dbo.UserNotification (
    UserNotificationId INT IDENTITY(1,1) NOT NULL,
    NotificationId    INT NOT NULL,
    UserId            INT NOT NULL,
    IsRead            BIT NOT NULL
        CONSTRAINT DF_UserNotification_IsRead DEFAULT 0,
    ReadAt            DATETIME2 NULL,
    CreatedAt         DATETIME2 NOT NULL
        CONSTRAINT DF_UserNotification_CreatedAt DEFAULT SYSUTCDATETIME(),

    CONSTRAINT PK_UserNotification
        PRIMARY KEY (UserNotificationId),

    CONSTRAINT FK_UserNotification_Notification
        FOREIGN KEY (NotificationId)
        REFERENCES dbo.Notification(NotificationId),

    CONSTRAINT FK_UserNotification_User
        FOREIGN KEY (UserId)
        REFERENCES dbo.[User](UserId),

    CONSTRAINT UQ_UserNotification
        UNIQUE (NotificationId, UserId)
);
GO

CREATE INDEX IX_UserNotification_UserId_CreatedAt
ON dbo.UserNotification(UserId, CreatedAt DESC);
GO

-- 41. Warranty
CREATE TABLE dbo.Warranty (
    WarrantyId      INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NOT NULL,
    InvoiceId       INT             NULL,
    WarrantyCode    NVARCHAR(50)    NOT NULL,
    StartDate       DATE            NOT NULL,
    EndDate         DATE            NOT NULL,
    Terms           NVARCHAR(2000)  NULL,
    Status          INT             NOT NULL CONSTRAINT DF_Warranty_Status DEFAULT (1), -- 1: ACTIVE
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Warranty_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_Warranty PRIMARY KEY (WarrantyId),
    CONSTRAINT FK_Warranty_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId),
    CONSTRAINT FK_Warranty_Invoice FOREIGN KEY (InvoiceId) REFERENCES dbo.Invoice(InvoiceId)
);
GO

-- 42. WarrantyRequest
CREATE TABLE dbo.WarrantyRequest (
    WarrantyRequestId INT IDENTITY(1,1) NOT NULL,
    WarrantyId      INT             NOT NULL,
    CustomerId      INT             NOT NULL,
    IssueDescription NVARCHAR(2000) NOT NULL,
    Status          INT             NOT NULL CONSTRAINT DF_WarrantyRequest_Status DEFAULT (1), -- 1: OPEN
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_WarrantyRequest_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    CONSTRAINT PK_WarrantyRequest PRIMARY KEY (WarrantyRequestId),
    CONSTRAINT FK_WarrantyRequest_Warranty FOREIGN KEY (WarrantyId) REFERENCES dbo.Warranty(WarrantyId),
    CONSTRAINT FK_WarrantyRequest_Customer FOREIGN KEY (CustomerId) REFERENCES dbo.CustomerProfile(CustomerId)
);
GO

-- 43. WarrantyHistory
CREATE TABLE dbo.WarrantyHistory (
    WarrantyHistoryId INT IDENTITY(1,1) NOT NULL,
    WarrantyRequestId INT           NOT NULL,
    ChangedByUserId INT             NULL,
    OldStatus       INT             NULL,
    NewStatus       INT             NOT NULL,
    Note            NVARCHAR(500)   NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_WarrantyHistory_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_WarrantyHistory PRIMARY KEY (WarrantyHistoryId),
    CONSTRAINT FK_WarrantyHistory_WarrantyRequest FOREIGN KEY (WarrantyRequestId) REFERENCES dbo.WarrantyRequest(WarrantyRequestId),
    CONSTRAINT FK_WarrantyHistory_User FOREIGN KEY (ChangedByUserId) REFERENCES dbo.[User](UserId)
);
GO

-- 44. Conversation
CREATE TABLE dbo.Conversation (
    ConversationId  INT IDENTITY(1,1) NOT NULL,
    RepairRequestId INT             NULL,
    Status          INT             NOT NULL CONSTRAINT DF_Conversation_Status DEFAULT (1), -- 1: OPEN
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Conversation_CreatedAt DEFAULT SYSUTCDATETIME(),
    UpdatedAt       DATETIME2       NULL,
    IsDeleted       BIT             NOT NULL CONSTRAINT DF_Conversation_IsDeleted DEFAULT (0),
    DeletedAt       DATETIME2       NULL,
    CONSTRAINT PK_Conversation PRIMARY KEY (ConversationId),
    CONSTRAINT FK_Conversation_Request FOREIGN KEY (RepairRequestId) REFERENCES dbo.RepairRequest(RepairRequestId)
);
GO

-- 45. ConversationMember
CREATE TABLE dbo.ConversationMember (
    ConversationMemberId INT IDENTITY(1,1) NOT NULL,
    ConversationId  INT             NOT NULL,
    UserId          INT             NOT NULL,
    JoinedAt        DATETIME2       NOT NULL CONSTRAINT DF_ConversationMember_JoinedAt DEFAULT SYSUTCDATETIME(),
    LeftAt          DATETIME2       NULL,           -- soft leave: giữ dòng để lịch sử tin nhắn còn nguyên
    LastReadAt      DATETIME2       NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_ConversationMember_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_ConversationMember PRIMARY KEY (ConversationMemberId),
    CONSTRAINT UQ_ConversationMember UNIQUE (ConversationId, UserId),
    CONSTRAINT FK_ConversationMember_Conversation FOREIGN KEY (ConversationId) REFERENCES dbo.Conversation(ConversationId),
    CONSTRAINT FK_ConversationMember_User FOREIGN KEY (UserId) REFERENCES dbo.[User](UserId)
);
GO

-- 46. Message
CREATE TABLE dbo.Message (
    MessageId       INT IDENTITY(1,1) NOT NULL,
    ConversationId  INT             NOT NULL,
    SenderUserId    INT             NOT NULL,
    Content         NVARCHAR(MAX)   NULL,
    IsDeleted       BIT             NOT NULL CONSTRAINT DF_Message_IsDeleted DEFAULT (0),
    DeletedAt       DATETIME2       NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_Message_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_Message PRIMARY KEY (MessageId),
    CONSTRAINT FK_Message_Conversation FOREIGN KEY (ConversationId) REFERENCES dbo.Conversation(ConversationId),
    CONSTRAINT FK_Message_Sender FOREIGN KEY (SenderUserId) REFERENCES dbo.[User](UserId)
);
GO

-- 47. MessageAttachment
CREATE TABLE dbo.MessageAttachment (
    MessageAttachmentId INT IDENTITY(1,1) NOT NULL,
    MessageId       INT             NOT NULL,
    FileUrl         NVARCHAR(500)   NOT NULL,
    FileType        NVARCHAR(50)    NULL,
    CreatedAt       DATETIME2       NOT NULL CONSTRAINT DF_MessageAttachment_CreatedAt DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_MessageAttachment PRIMARY KEY (MessageAttachmentId),
    CONSTRAINT FK_MessageAttachment_Message FOREIGN KEY (MessageId) REFERENCES dbo.Message(MessageId) ON DELETE CASCADE
);
GO

/* ==================================================================
   PHASE 2 - CONSTRAINTS (FK phức hợp, UNIQUE, CHECK)
   ================================================================== */

-- 2.1 Ràng buộc toàn vẹn phức hợp (thay cho kiểm tra bằng trigger/app)

-- Ward phải thuộc đúng Province của Address
ALTER TABLE dbo.Ward ADD CONSTRAINT UQ_Ward_WardProvince UNIQUE (WardId, ProvinceId);
ALTER TABLE dbo.Address ADD CONSTRAINT FK_Address_WardProvince
    FOREIGN KEY (WardId, ProvinceId) REFERENCES dbo.Ward(WardId, ProvinceId);
GO

-- Địa chỉ mặc định / địa chỉ của yêu cầu sửa phải thuộc đúng khách hàng
-- (khi DefaultAddressId / AddressId = NULL thì FK không được kiểm tra)
ALTER TABLE dbo.Address ADD CONSTRAINT UQ_Address_AddressCustomer UNIQUE (AddressId, CustomerId);
ALTER TABLE dbo.CustomerProfile ADD CONSTRAINT FK_CustomerProfile_DefaultAddress
    FOREIGN KEY (DefaultAddressId, CustomerId) REFERENCES dbo.Address(AddressId, CustomerId);
ALTER TABLE dbo.RepairRequest ADD CONSTRAINT FK_RepairRequest_AddressCustomer
    FOREIGN KEY (AddressId, CustomerId) REFERENCES dbo.Address(AddressId, CustomerId);
GO

-- Invoice/Review lưu trùng CustomerId, ShopId với RepairRequest => bắt buộc phải khớp
ALTER TABLE dbo.RepairRequest ADD CONSTRAINT UQ_RepairRequest_Ref UNIQUE (RepairRequestId, CustomerId, ShopId);
ALTER TABLE dbo.Invoice ADD CONSTRAINT FK_Invoice_RequestRef
    FOREIGN KEY (RepairRequestId, CustomerId, ShopId) REFERENCES dbo.RepairRequest(RepairRequestId, CustomerId, ShopId);
ALTER TABLE dbo.Review ADD CONSTRAINT FK_Review_RequestRef
    FOREIGN KEY (RepairRequestId, CustomerId, ShopId) REFERENCES dbo.RepairRequest(RepairRequestId, CustomerId, ShopId);
GO

-- Người gửi tin nhắn phải là thành viên của cuộc trò chuyện
ALTER TABLE dbo.Message ADD CONSTRAINT FK_Message_Member
    FOREIGN KEY (ConversationId, SenderUserId) REFERENCES dbo.ConversationMember(ConversationId, UserId);
GO

-- 2.2 CHECK
ALTER TABLE dbo.TechnicianProfile ADD CONSTRAINT CK_TechnicianProfile_Rating CHECK (RatingAverage BETWEEN 0 AND 5);
ALTER TABLE dbo.Shop              ADD CONSTRAINT CK_Shop_Rating              CHECK (RatingAverage BETWEEN 0 AND 5);
ALTER TABLE dbo.ServicePrice      ADD CONSTRAINT CK_ServicePrice_Price       CHECK (Price >= 0);
ALTER TABLE dbo.RepairItem        ADD CONSTRAINT CK_RepairItem_DefaultPrice  CHECK (DefaultPrice >= 0);
ALTER TABLE dbo.RepairPart        ADD CONSTRAINT CK_RepairPart_CurrentPrice  CHECK (CurrentPrice >= 0);
ALTER TABLE dbo.RepairSchedule    ADD CONSTRAINT CK_RepairSchedule_TimeRange CHECK (EndTime > StartTime);
ALTER TABLE dbo.Quote             ADD CONSTRAINT CK_Quote_Amounts            CHECK (TotalAmount >= 0);
ALTER TABLE dbo.QuoteDetail       ADD CONSTRAINT CK_QuoteDetail_Quantity     CHECK (Quantity > 0);
ALTER TABLE dbo.Invoice           ADD CONSTRAINT CK_Invoice_Amounts          CHECK (TotalAmount >= 0);
ALTER TABLE dbo.Payment           ADD CONSTRAINT CK_Payment_Amount           CHECK (Amount > 0);
ALTER TABLE dbo.Review            ADD CONSTRAINT CK_Review_Rating            CHECK (Rating BETWEEN 1 AND 5);
ALTER TABLE dbo.Review ADD CONSTRAINT CK_Review_Type CHECK ((ReviewType = 1 AND TechnicianId IS NULL) OR (ReviewType = 2 AND TechnicianId IS NOT NULL));
GO

ALTER TABLE dbo.[User]   ADD CONSTRAINT CK_User_Role    CHECK (RoleType BETWEEN 1 AND 4);
ALTER TABLE dbo.[User]   ADD CONSTRAINT CK_User_Contact CHECK (Phone IS NOT NULL OR Email IS NOT NULL);
ALTER TABLE dbo.Address  ADD CONSTRAINT CK_Address_Owner CHECK (
    (OwnerType = 1 AND CustomerId IS NOT NULL) OR (OwnerType = 2 AND CustomerId IS NULL));
ALTER TABLE dbo.Location ADD CONSTRAINT CK_Location_Range CHECK (
    Latitude BETWEEN -90 AND 90 AND Longitude BETWEEN -180 AND 180);
ALTER TABLE dbo.ServicePrice ADD CONSTRAINT CK_ServicePrice_Range CHECK (
        (MinPrice IS NULL OR MinPrice >= 0)
    AND (MaxPrice IS NULL OR MaxPrice >= ISNULL(MinPrice, 0))
    AND (EffectiveTo IS NULL OR EffectiveTo > EffectiveFrom));
ALTER TABLE dbo.RepairRequest ADD CONSTRAINT CK_RepairRequest_Method CHECK (RepairMethod IN (1, 2));
-- Sửa tại nhà (1) bắt buộc có địa chỉ; sửa tại shop (2) thì không cần
ALTER TABLE dbo.RepairRequest ADD CONSTRAINT CK_RepairRequest_Address CHECK (RepairMethod = 2 OR AddressId IS NOT NULL);
ALTER TABLE dbo.RepairRequest ADD CONSTRAINT CK_RepairRequest_Time CHECK (
    PreferredTimeFrom IS NULL OR PreferredTimeTo IS NULL OR PreferredTimeTo > PreferredTimeFrom);
ALTER TABLE dbo.QuoteDetail ADD CONSTRAINT CK_QuoteDetail_Item CHECK (
    (ItemType = 1 AND ServiceRefId    IS NOT NULL AND RepairItemRefId IS NULL     AND RepairPartRefId IS NULL) OR
    (ItemType = 2 AND RepairItemRefId IS NOT NULL AND ServiceRefId    IS NULL     AND RepairPartRefId IS NULL) OR
    (ItemType = 3 AND RepairPartRefId IS NOT NULL AND ServiceRefId    IS NULL     AND RepairItemRefId IS NULL));
ALTER TABLE dbo.QuoteDetail     ADD CONSTRAINT CK_QuoteDetail_UnitPrice CHECK (UnitPrice >= 0);
ALTER TABLE dbo.InvoiceDetail   ADD CONSTRAINT CK_InvoiceDetail         CHECK (Quantity > 0 AND UnitPrice >= 0);
ALTER TABLE dbo.RepairPartUsage ADD CONSTRAINT CK_RepairPartUsage       CHECK (Quantity > 0 AND UnitPriceAtUsage >= 0);
ALTER TABLE dbo.Warranty        ADD CONSTRAINT CK_Warranty_Dates        CHECK (EndDate >= StartDate);
GO

-- 2.3 UNIQUE / filtered UNIQUE
CREATE UNIQUE INDEX UX_Province_Code             ON dbo.Province(ProvinceCode);
CREATE UNIQUE INDEX UX_Ward_Province_Code        ON dbo.Ward(ProvinceId, WardCode);
CREATE UNIQUE INDEX UX_User_Email                ON dbo.[User](Email) WHERE Email IS NOT NULL;
CREATE UNIQUE INDEX UX_User_Phone                ON dbo.[User](Phone) WHERE Phone IS NOT NULL;
CREATE UNIQUE INDEX UX_CustomerProfile_User      ON dbo.CustomerProfile(UserId);
CREATE UNIQUE INDEX UX_ManagerProfile_User       ON dbo.ManagerProfile(UserId);
CREATE UNIQUE INDEX UX_TechnicianProfile_User    ON dbo.TechnicianProfile(UserId);
CREATE UNIQUE INDEX UX_Location_Address          ON dbo.Location(AddressId);
CREATE UNIQUE INDEX UX_ShopService               ON dbo.ShopService(ShopId, ServiceId);
CREATE UNIQUE INDEX UX_ServicePrice_Active       ON dbo.ServicePrice(ShopServiceId) WHERE IsActive = 1;
CREATE UNIQUE INDEX UX_TechSpec                  ON dbo.TechnicianSpecialization(TechnicianId, ServiceId);
CREATE UNIQUE INDEX UX_ShopMember_Shop_Manager_Active ON dbo.ShopMember(ShopId, ManagerId) WHERE LeftAt IS NULL;
CREATE UNIQUE INDEX UX_ShopMember_Shop_Owner_Active   ON dbo.ShopMember(ShopId) WHERE ShopRole = 1 AND LeftAt IS NULL;
CREATE UNIQUE INDEX UX_TechnicianShop_Active    ON dbo.TechnicianShop(TechnicianId, ShopId) WHERE LeftAt IS NULL;
CREATE UNIQUE INDEX UX_TechnicianShop_Primary    ON dbo.TechnicianShop(TechnicianId) WHERE IsPrimary = 1 AND LeftAt IS NULL;
CREATE UNIQUE INDEX UX_ShopImage_Primary         ON dbo.ShopImage(ShopId) WHERE IsPrimary = 1;
CREATE UNIQUE INDEX UX_RepairItem_Code           ON dbo.RepairItem(ItemCode);
CREATE UNIQUE INDEX UX_RepairPart_Code           ON dbo.RepairPart(PartCode);
CREATE UNIQUE INDEX UX_RepairRequestService      ON dbo.RepairRequestService(RepairRequestId, ServiceId);
CREATE UNIQUE INDEX UX_RepairSchedule_Current    ON dbo.RepairSchedule(RepairRequestId) WHERE IsCurrent = 1;
CREATE UNIQUE INDEX UX_Quote_Number              ON dbo.Quote(QuoteNumber);
CREATE UNIQUE INDEX UX_Invoice_Number            ON dbo.Invoice(InvoiceNumber);
CREATE UNIQUE INDEX UX_Warranty_Code             ON dbo.Warranty(WarrantyCode);
CREATE UNIQUE INDEX UX_Review_Request_Type       ON dbo.Review(RepairRequestId, ReviewType);
CREATE UNIQUE INDEX UX_NotificationTemplate_Code ON dbo.NotificationTemplate(TemplateCode);
CREATE UNIQUE INDEX UX_PaymentTransaction_Code   ON dbo.PaymentTransaction(TransactionCode) WHERE TransactionCode IS NOT NULL;
GO

-- 2.4 Index cho các đường truy vấn nóng (chạy TRƯỚC đoạn tự sinh index FK)
CREATE INDEX IX_Location_LatLng           ON dbo.Location(Latitude, Longitude) INCLUDE (AddressId);
CREATE INDEX IX_RepairRequest_Shop_Status ON dbo.RepairRequest(ShopId, Status, CreatedAt DESC);
CREATE INDEX IX_RepairRequest_Customer    ON dbo.RepairRequest(CustomerId, CreatedAt DESC);
CREATE INDEX IX_Message_Conversation      ON dbo.Message(ConversationId, CreatedAt);
CREATE INDEX IX_UserNotification_User     ON dbo.UserNotification(UserId, IsRead, CreatedAt DESC);
CREATE INDEX IX_Review_Shop_Status        ON dbo.Review(ShopId, Status) INCLUDE (Rating);
CREATE INDEX IX_Review_Technician_Status  ON dbo.Review(TechnicianId, Status) INCLUDE (Rating) WHERE TechnicianId IS NOT NULL;
-- Phục vụ trigger chống trùng lịch thợ (range lock theo thợ + thời gian)
CREATE INDEX IX_RepairSchedule_Tech_Time  ON dbo.RepairSchedule(TechnicianId, StartTime) INCLUDE (EndTime, IsCurrent, CancelledAt);
GO

-- Tự sinh index cho mọi cột FK còn chưa được index (SQL Server không tự tạo).
-- DISTINCT để một cột nằm trong nhiều FK không bị tạo trùng tên index.
DECLARE @sql NVARCHAR(MAX);
SELECT @sql = STRING_AGG(CAST(
    N'CREATE INDEX ' + QUOTENAME(N'IX_' + x.TableName + N'_' + x.ColumnName)
  + N' ON ' + QUOTENAME(x.SchemaName) + N'.' + QUOTENAME(x.TableName) + N'(' + QUOTENAME(x.ColumnName) + N');'
  AS NVARCHAR(MAX)), CHAR(10))
FROM (
    SELECT DISTINCT s.name AS SchemaName, t.name AS TableName, c.name AS ColumnName
    FROM sys.foreign_key_columns fkc
    JOIN sys.tables  t ON t.object_id = fkc.parent_object_id
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    JOIN sys.columns c ON c.object_id = fkc.parent_object_id AND c.column_id = fkc.parent_column_id
    WHERE NOT EXISTS (
        SELECT 1 FROM sys.index_columns ic
        WHERE ic.object_id = fkc.parent_object_id
          AND ic.column_id = fkc.parent_column_id
          AND ic.key_ordinal = 1)
) x;
IF @sql IS NOT NULL EXEC sys.sp_executesql @sql;
GO

/* ==================================================================
   PHASE 3 - TRIGGERS
   ================================================================== */

-- Trigger 1: Address là immutable (so sánh giá trị thật, phân biệt hoa/thường và khoảng trắng cuối)
CREATE TRIGGER dbo.trg_Address_PreventContentUpdate
ON dbo.Address
AFTER UPDATE
AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (
        SELECT 1
        FROM inserted i JOIN deleted d ON d.AddressId = i.AddressId
        WHERE i.OwnerType <> d.OwnerType
           OR ISNULL(i.CustomerId, -1) <> ISNULL(d.CustomerId, -1)
           OR i.ProvinceId <> d.ProvinceId
           OR i.WardId <> d.WardId
           OR i.AddressLine COLLATE Latin1_General_BIN2 <> d.AddressLine COLLATE Latin1_General_BIN2
           OR DATALENGTH(i.AddressLine) <> DATALENGTH(d.AddressLine)
           OR ISNULL(i.RecipientName, N'')  COLLATE Latin1_General_BIN2 <> ISNULL(d.RecipientName, N'')  COLLATE Latin1_General_BIN2
           OR ISNULL(DATALENGTH(i.RecipientName), -1)  <> ISNULL(DATALENGTH(d.RecipientName), -1)
           OR ISNULL(i.RecipientPhone, N'') COLLATE Latin1_General_BIN2 <> ISNULL(d.RecipientPhone, N'') COLLATE Latin1_General_BIN2
           OR ISNULL(DATALENGTH(i.RecipientPhone), -1) <> ISNULL(DATALENGTH(d.RecipientPhone), -1)
           OR i.CreatedAt <> d.CreatedAt)
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50001, N'Address là immutable. Hãy INSERT địa chỉ mới và set SupersededByAddressId.', 1;
    END
END
GO

-- Trigger 2: Ghi lịch sử trạng thái RepairRequest (cả lúc tạo mới) + người thực hiện.
-- App gọi EXEC sp_set_session_context N'UserId', @id; trước khi INSERT/UPDATE.
CREATE TRIGGER dbo.trg_RepairRequest_StatusHistory
ON dbo.RepairRequest
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @UserId INT = TRY_CAST(SESSION_CONTEXT(N'UserId') AS INT);

    INSERT INTO dbo.RepairRequestStatusHistory (RepairRequestId, OldStatus, NewStatus, ChangedByUserId, Reason)
    SELECT i.RepairRequestId, d.Status, i.Status, @UserId,
           CASE WHEN d.RepairRequestId IS NULL THEN N'Tạo yêu cầu' ELSE N'Thay đổi trạng thái' END
    FROM inserted i
    LEFT JOIN deleted d ON d.RepairRequestId = i.RepairRequestId
    WHERE d.RepairRequestId IS NULL OR i.Status <> d.Status;
END
GO

-- Trigger 3: Tự cập nhật điểm đánh giá của Shop VÀ Technician.
-- Review.TechnicianId (nếu có) phải là thợ đã được phân công cho yêu cầu đó.
CREATE TRIGGER dbo.trg_Review_UpdateRatings
ON dbo.Review
AFTER INSERT, UPDATE, DELETE
AS
BEGIN
    SET NOCOUNT ON;

    IF EXISTS (
        SELECT 1 FROM inserted i
        WHERE i.ReviewType = 2 AND i.TechnicianId IS NOT NULL
          AND NOT EXISTS (SELECT 1 FROM dbo.RepairAssignment a
                          WHERE a.RepairRequestId = i.RepairRequestId AND a.TechnicianId = i.TechnicianId))
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50011, N'Thợ được đánh giá chưa từng được phân công cho yêu cầu sửa chữa này.', 1;
    END

    UPDATE s
    SET RatingAverage = ISNULL((SELECT CAST(AVG(CAST(r.Rating AS DECIMAL(9,4))) AS DECIMAL(3,2))
                                FROM dbo.Review r WHERE r.ShopId = s.ShopId AND r.ReviewType = 1 AND r.Status = 1), 0)
    FROM dbo.Shop s
    WHERE s.ShopId IN (SELECT ShopId FROM inserted UNION SELECT ShopId FROM deleted);

    UPDATE tp
    SET RatingAverage = ISNULL((SELECT CAST(AVG(CAST(r.Rating AS DECIMAL(9,4))) AS DECIMAL(3,2))
                                FROM dbo.Review r WHERE r.TechnicianId = tp.TechnicianId AND r.ReviewType = 2 AND r.Status = 1), 0)
    FROM dbo.TechnicianProfile tp
    WHERE tp.TechnicianId IN (SELECT TechnicianId FROM inserted WHERE TechnicianId IS NOT NULL
                              UNION
                              SELECT TechnicianId FROM deleted  WHERE TechnicianId IS NOT NULL);
END
GO

-- Trigger 4: Quote.TotalAmount luôn = tổng QuoteDetail.Amount
CREATE TRIGGER dbo.trg_QuoteDetail_SyncTotal
ON dbo.QuoteDetail
AFTER INSERT, UPDATE, DELETE
AS
BEGIN
    SET NOCOUNT ON;
    UPDATE q
    SET TotalAmount = ISNULL((SELECT SUM(d.Amount) FROM dbo.QuoteDetail d WHERE d.QuoteId = q.QuoteId), 0)
    FROM dbo.Quote q
    WHERE q.QuoteId IN (SELECT QuoteId FROM inserted UNION SELECT QuoteId FROM deleted);
END
GO

-- Trigger 5: Invoice.TotalAmount luôn = tổng InvoiceDetail.Amount
CREATE TRIGGER dbo.trg_InvoiceDetail_SyncTotal
ON dbo.InvoiceDetail
AFTER INSERT, UPDATE, DELETE
AS
BEGIN
    SET NOCOUNT ON;
    UPDATE v
    SET TotalAmount = ISNULL((SELECT SUM(d.Amount) FROM dbo.InvoiceDetail d WHERE d.InvoiceId = v.InvoiceId), 0)
    FROM dbo.Invoice v
    WHERE v.InvoiceId IN (SELECT InvoiceId FROM inserted UNION SELECT InvoiceId FROM deleted);
END
GO

-- Trigger 6: Chặn trùng lịch của cùng một thợ (chỉ tính lịch hiện hành, chưa hủy).
-- UPDLOCK + HOLDLOCK khóa range để 2 giao dịch đồng thời không cùng lọt qua.
CREATE TRIGGER dbo.trg_RepairSchedule_NoOverlap
ON dbo.RepairSchedule
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;
    IF NOT (UPDATE(TechnicianId) OR UPDATE(StartTime) OR UPDATE(EndTime)
            OR UPDATE(IsCurrent) OR UPDATE(CancelledAt))
        RETURN;

    IF EXISTS (
        SELECT 1
        FROM inserted i
        JOIN dbo.RepairSchedule s WITH (UPDLOCK, HOLDLOCK)
          ON s.TechnicianId = i.TechnicianId
         AND s.RepairScheduleId <> i.RepairScheduleId
         AND s.IsCurrent = 1
         AND s.CancelledAt IS NULL
         AND s.StartTime < i.EndTime
         AND s.EndTime   > i.StartTime
        WHERE i.IsCurrent = 1 AND i.CancelledAt IS NULL)
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50010, N'Thợ đã có lịch khác trùng khoảng thời gian này.', 1;
    END
END
GO

-- Trigger 7 (tự sinh): tự set UpdatedAt = giờ UTC cho mọi bảng có cột UpdatedAt.
-- Nếu app chủ động set UpdatedAt trong câu UPDATE thì trigger tôn trọng giá trị đó.
DECLARE @sql NVARCHAR(MAX) = N'';
SELECT @sql += N'EXEC(N''CREATE OR ALTER TRIGGER ' + QUOTENAME(s.name) + N'.' + QUOTENAME(N'trg_' + t.name + N'_SetUpdatedAt')
    + N' ON ' + QUOTENAME(s.name) + N'.' + QUOTENAME(t.name)
    + N' AFTER UPDATE AS BEGIN SET NOCOUNT ON; IF UPDATE(UpdatedAt) RETURN; '
    + N'UPDATE x SET x.UpdatedAt = SYSUTCDATETIME() FROM ' + QUOTENAME(s.name) + N'.' + QUOTENAME(t.name)
    + N' x JOIN inserted i ON i.' + QUOTENAME(pk.name) + N' = x.' + QUOTENAME(pk.name) + N'; END'');' + CHAR(10)
FROM sys.tables t
JOIN sys.schemas s   ON s.schema_id = t.schema_id
JOIN sys.columns uc  ON uc.object_id = t.object_id AND uc.name = N'UpdatedAt'
JOIN sys.indexes pki ON pki.object_id = t.object_id AND pki.is_primary_key = 1
JOIN sys.index_columns pkic ON pkic.object_id = t.object_id AND pkic.index_id = pki.index_id AND pkic.key_ordinal = 1
JOIN sys.columns pk  ON pk.object_id = t.object_id AND pk.column_id = pkic.column_id;
EXEC sys.sp_executesql @sql;
GO

/* ==================================================================
   PHASE 4 - TYPE & STORED PROCEDURE
   ================================================================== */

CREATE TYPE dbo.IntIdList AS TABLE (Id INT NOT NULL);
GO

CREATE PROCEDURE dbo.sp_CreateRepairRequest
    @CustomerId         INT,
    @ShopId             INT,
    @AddressId          INT = NULL,          -- bắt buộc khi @RepairMethod = 1 (tại nhà)
    @RepairMethod       INT = 1,             -- 1: AtHome, 2: AtShop
    @Description        NVARCHAR(2000) = NULL,
    @PreferredDate      DATE = NULL,
    @PreferredTimeFrom  TIME = NULL,
    @PreferredTimeTo    TIME = NULL,
    @ServiceIds         dbo.IntIdList READONLY,
    @NewRepairRequestId INT OUTPUT
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        IF @RepairMethod NOT IN (1, 2)
            THROW 50003, N'RepairMethod không hợp lệ (1: tại nhà, 2: tại shop).', 1;

        IF NOT EXISTS (SELECT 1 FROM @ServiceIds)
            THROW 50004, N'Phải có ít nhất 1 ServiceId.', 1;

        IF NOT EXISTS (SELECT 1 FROM dbo.CustomerProfile c
                       JOIN dbo.[User] u ON u.UserId = c.UserId
                       WHERE c.CustomerId = @CustomerId AND u.Status = 1)
            THROW 50008, N'Khách hàng không tồn tại hoặc tài khoản không hoạt động.', 1;

        IF @RepairMethod = 1
        BEGIN
            IF @AddressId IS NULL
                THROW 50009, N'Sửa tại nhà bắt buộc phải có địa chỉ.', 1;

            IF NOT EXISTS (SELECT 1 FROM dbo.Address
                           WHERE AddressId = @AddressId AND OwnerType = 1
                             AND CustomerId = @CustomerId AND SupersededByAddressId IS NULL)
                THROW 50005, N'Địa chỉ không thuộc khách hàng này hoặc đã bị thay thế.', 1;
        END
        ELSE
            SET @AddressId = NULL;           -- sửa tại shop: không lưu địa chỉ khách

        IF NOT EXISTS (SELECT 1 FROM dbo.Shop WHERE ShopId = @ShopId AND Status = 1 AND IsVerified = 1)
            THROW 50006, N'Cửa hàng không tồn tại hoặc không hoạt động.', 1;

        IF EXISTS (SELECT 1 FROM (SELECT DISTINCT Id FROM @ServiceIds) x
                   WHERE NOT EXISTS (SELECT 1
                                     FROM dbo.ShopService ss
                                     JOIN dbo.Service sv ON sv.ServiceId = ss.ServiceId
                                     WHERE ss.ShopId = @ShopId AND ss.ServiceId = x.Id
                                       AND ss.IsActive = 1 AND sv.IsActive = 1))
            THROW 50007, N'Có dịch vụ không được cửa hàng cung cấp.', 1;

        BEGIN TRANSACTION;

        INSERT INTO dbo.RepairRequest (CustomerId, ShopId, AddressId, RepairMethod, Description,
                                       PreferredDate, PreferredTimeFrom, PreferredTimeTo, Status)
        VALUES (@CustomerId, @ShopId, @AddressId, @RepairMethod, @Description,
                @PreferredDate, @PreferredTimeFrom, @PreferredTimeTo, 1);
        SET @NewRepairRequestId = SCOPE_IDENTITY();

        INSERT INTO dbo.RepairRequestService (RepairRequestId, ServiceId)
        SELECT DISTINCT @NewRepairRequestId, Id FROM @ServiceIds;

        COMMIT TRANSACTION;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
        THROW;
    END CATCH
END
GO

/* PHASE 5 - V5 PARTNER WORKFLOW: hồ sơ, chứng từ, lịch sử và kích hoạt Manager */
CREATE TABLE dbo.PartnerRequest(
    PartnerRequestId INT IDENTITY PRIMARY KEY,
    Kind INT NOT NULL CHECK(Kind BETWEEN 1 AND 4),
    State INT NOT NULL CHECK(State BETWEEN 1 AND 7),
    IsOpen BIT NOT NULL,
    ShopId INT NULL REFERENCES dbo.Shop(ShopId),
    TechnicianId INT NULL REFERENCES dbo.TechnicianProfile(TechnicianId),
    SubmittedByUserId INT NOT NULL REFERENCES dbo.[User](UserId),
    RecipientUserId INT NULL REFERENCES dbo.[User](UserId),
    RecipientEmail NVARCHAR(255) NULL,
    Reason NVARCHAR(2000) NULL,
    ReviewNote NVARCHAR(2000) NULL,
    ReviewedByUserId INT NULL REFERENCES dbo.[User](UserId),
    PreviousShopStatus INT NULL,
    CreatedAt DATETIME2 NOT NULL,
    AcceptedAt DATETIME2 NULL,
    SubmittedAt DATETIME2 NULL,
    ReviewedAt DATETIME2 NULL,
    CompletedAt DATETIME2 NULL,
    CONSTRAINT CK_PartnerRequest_Target CHECK((Kind=2 AND TechnicianId IS NOT NULL AND ShopId IS NULL) OR (Kind IN (1,3,4) AND ShopId IS NOT NULL AND TechnicianId IS NULL)),
    CONSTRAINT CK_PartnerRequest_Open CHECK((IsOpen=1 AND State IN(1,2,3,4)) OR (IsOpen=0 AND State IN(5,6,7))),
    CONSTRAINT CK_PartnerRequest_Recipient CHECK((Kind=3 AND RecipientEmail IS NOT NULL) OR (Kind<>3 AND RecipientEmail IS NULL AND RecipientUserId IS NULL))
);
CREATE UNIQUE INDEX UX_PartnerRequest_OpenShop ON dbo.PartnerRequest(ShopId) WHERE IsOpen=1 AND ShopId IS NOT NULL;
CREATE UNIQUE INDEX UX_PartnerRequest_OpenTech ON dbo.PartnerRequest(TechnicianId) WHERE IsOpen=1 AND TechnicianId IS NOT NULL;
CREATE INDEX IX_PartnerRequest_Recipient ON dbo.PartnerRequest(RecipientEmail,State);
CREATE INDEX IX_PartnerRequest_Submitter ON dbo.PartnerRequest(SubmittedByUserId,State);
CREATE TABLE dbo.PartnerDocument(
    PartnerDocumentId INT IDENTITY PRIMARY KEY,
    PartnerRequestId INT NOT NULL REFERENCES dbo.PartnerRequest(PartnerRequestId),
    UploadedByUserId INT NOT NULL REFERENCES dbo.[User](UserId),
    DocumentType NVARCHAR(40) NOT NULL,
    FileName NVARCHAR(255) NOT NULL,
    ContentType NVARCHAR(100) NOT NULL,
    Content VARBINARY(MAX) NOT NULL CHECK(DATALENGTH(Content) BETWEEN 1 AND 5242880),
    CreatedAt DATETIME2 NOT NULL
);
CREATE INDEX IX_PartnerDocument_Request ON dbo.PartnerDocument(PartnerRequestId);
CREATE TABLE dbo.PartnerRequestEvent(
    PartnerRequestEventId INT IDENTITY PRIMARY KEY,
    PartnerRequestId INT NOT NULL REFERENCES dbo.PartnerRequest(PartnerRequestId),
    ActorUserId INT NOT NULL REFERENCES dbo.[User](UserId),
    State INT NOT NULL CHECK(State BETWEEN 1 AND 7),
    Note NVARCHAR(2000) NULL,
    CreatedAt DATETIME2 NOT NULL
);
CREATE INDEX IX_PartnerRequestEvent_Request ON dbo.PartnerRequestEvent(PartnerRequestId);
CREATE TABLE dbo.ManagerActivation(
    UserId INT PRIMARY KEY REFERENCES dbo.[User](UserId),
    ShopId INT NOT NULL REFERENCES dbo.Shop(ShopId),
    CodeHash NVARCHAR(512) NOT NULL,
    FailedAttempts INT NOT NULL CHECK(FailedAttempts BETWEEN 0 AND 5),
    ExpiresAt DATETIME2 NOT NULL,
    SentAt DATETIME2 NOT NULL,
    UsedAt DATETIME2 NULL
);
CREATE TABLE dbo.AdminActionLog(
    AdminActionLogId INT IDENTITY PRIMARY KEY,
    ActorUserId INT NOT NULL REFERENCES dbo.[User](UserId),
    Action NVARCHAR(50) NOT NULL,
    EntityId INT NOT NULL,
    Note NVARCHAR(2000) NULL,
    CreatedAt DATETIME2 NOT NULL
);
GO

-- Defense in depth: covers old stored procedures and new/old web/API booking paths.
CREATE OR ALTER TRIGGER dbo.trg_RepairRequest_VerifiedShop ON dbo.RepairRequest AFTER INSERT AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.Shop s WITH (UPDLOCK,HOLDLOCK) ON s.ShopId=i.ShopId WHERE s.IsVerified=0 OR s.Status<>1)
        THROW 51001,N'Shop must be verified and active to receive new requests.',1;
END;
GO
-- New assignment only. Existing work may be completed by legacy technicians.
CREATE OR ALTER TRIGGER dbo.trg_RepairAssignment_VerifiedTechnician ON dbo.RepairAssignment AFTER INSERT AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.TechnicianProfile t ON t.TechnicianId=i.TechnicianId JOIN dbo.[User] u ON u.UserId=t.UserId WHERE t.IsVerified=0 OR u.Status<>1)
        THROW 51002,N'Technician must be verified and active for new assignments.',1;
END;
GO
-- Prevent adding or reactivating a relationship without verification. Ending existing links is allowed.
CREATE OR ALTER TRIGGER dbo.trg_TechnicianShop_VerifiedMembership ON dbo.TechnicianShop AFTER INSERT,UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS(SELECT 1 FROM inserted i LEFT JOIN deleted d ON i.TechnicianShopId=d.TechnicianShopId
        JOIN dbo.TechnicianProfile t ON t.TechnicianId=i.TechnicianId JOIN dbo.[User] u ON u.UserId=t.UserId JOIN dbo.Shop s ON s.ShopId=i.ShopId
        WHERE i.Status=1 AND i.LeftAt IS NULL AND (d.TechnicianShopId IS NULL OR d.Status<>1 OR d.LeftAt IS NOT NULL OR d.TechnicianId<>i.TechnicianId OR d.ShopId<>i.ShopId)
        AND (t.IsVerified=0 OR u.Status<>1 OR s.IsVerified=0 OR s.Status<>1))
        THROW 51003,N'Shop and technician must be verified and active.',1;
END;
GO

-- V6: Avatar upload
IF OBJECT_ID(N'dbo.UserAvatar', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.UserAvatar (
        UserId INT NOT NULL CONSTRAINT PK_UserAvatar PRIMARY KEY,
        Token UNIQUEIDENTIFIER NOT NULL CONSTRAINT UQ_UserAvatar_Token UNIQUE,
        ContentType NVARCHAR(20) NOT NULL,
        Content VARBINARY(MAX) NOT NULL,
        UpdatedAt DATETIME2 NOT NULL,
        CONSTRAINT FK_UserAvatar_User FOREIGN KEY (UserId) REFERENCES dbo.[User](UserId) ON DELETE CASCADE,
        CONSTRAINT CK_UserAvatar_ContentType CHECK (ContentType IN (N'image/png', N'image/jpeg')),
        CONSTRAINT CK_UserAvatar_Length CHECK (DATALENGTH(Content) BETWEEN 1 AND 2097152)
    );
END;
GO

SET XACT_ABORT ON;
BEGIN TRY
 BEGIN TRANSACTION;
 IF OBJECT_ID(N'dbo.UserAvatar',N'U') IS NULL THROW 51110,N'Install V6 first.',1;
 IF OBJECT_ID(N'dbo.QuoteVersion',N'U') IS NOT NULL THROW 51111,N'V7 already installed; no changes.',1;
-- V7 tables and constraints; run in FixNearDB, in a transaction.
CREATE TABLE dbo.QuoteVersion (
 Id INT IDENTITY PRIMARY KEY, QuoteId INT NOT NULL REFERENCES dbo.Quote(QuoteId), VersionNo INT NOT NULL CHECK(VersionNo>0),
 ActorUserId INT NULL REFERENCES dbo.[User](UserId), CustomerVisible BIT NOT NULL, Reason NVARCHAR(500) NOT NULL,
 SnapshotJson NVARCHAR(MAX) NOT NULL CHECK(ISJSON(SnapshotJson)=1), CreatedAt DATETIME2 NOT NULL,
 CONSTRAINT UQ_QuoteVersion UNIQUE(QuoteId,VersionNo)
);
CREATE TABLE dbo.Complaint (
 Id INT IDENTITY PRIMARY KEY, RepairRequestId INT NOT NULL REFERENCES dbo.RepairRequest(RepairRequestId), ShopId INT NOT NULL REFERENCES dbo.Shop(ShopId), CustomerUserId INT NOT NULL REFERENCES dbo.[User](UserId),
 Subject NVARCHAR(200) NOT NULL, Description NVARCHAR(2000) NOT NULL, State INT NOT NULL CHECK(State IN(1,2,3,4)), IsOpen BIT NOT NULL, CreatedAt DATETIME2 NOT NULL, ClosedAt DATETIME2 NULL,
 CONSTRAINT CK_Complaint_State CHECK((State IN(1,2) AND IsOpen=1 AND ClosedAt IS NULL) OR (State IN(3,4) AND IsOpen=0 AND ClosedAt IS NOT NULL))
);
CREATE UNIQUE INDEX UX_Complaint_Open ON dbo.Complaint(RepairRequestId) WHERE IsOpen=1;
CREATE INDEX IX_Complaint_Shop ON dbo.Complaint(ShopId,IsOpen,CreatedAt);
CREATE TABLE dbo.ComplaintEvent (
 Id INT IDENTITY PRIMARY KEY, ComplaintId INT NOT NULL REFERENCES dbo.Complaint(Id), ActorUserId INT NOT NULL REFERENCES dbo.[User](UserId), State INT NOT NULL CHECK(State IN(1,2,3,4)), Note NVARCHAR(2000) NOT NULL, CreatedAt DATETIME2 NOT NULL
);
CREATE INDEX IX_ComplaintEvent_Complaint ON dbo.ComplaintEvent(ComplaintId,Id);
CREATE TABLE dbo.WorkShift (
 Id INT IDENTITY PRIMARY KEY, ShopId INT NOT NULL REFERENCES dbo.Shop(ShopId), TechnicianId INT NOT NULL REFERENCES dbo.TechnicianProfile(TechnicianId), CreatedByUserId INT NOT NULL REFERENCES dbo.[User](UserId),
 StartUtc DATETIME2 NOT NULL, EndUtc DATETIME2 NOT NULL, IsCancelled BIT NOT NULL, CreatedAt DATETIME2 NOT NULL,
 CONSTRAINT CK_WorkShift_Range CHECK(EndUtc>StartUtc AND DATEDIFF_BIG(SECOND,StartUtc,EndUtc)<=86400)
);
CREATE INDEX IX_WorkShift_Tech ON dbo.WorkShift(TechnicianId,IsCancelled,StartUtc,EndUtc);
CREATE INDEX IX_WorkShift_Shop ON dbo.WorkShift(ShopId,StartUtc);
CREATE TABLE dbo.ShopMedia (
 Id INT IDENTITY PRIMARY KEY, ShopId INT NOT NULL REFERENCES dbo.Shop(ShopId), ShopImageId INT NULL REFERENCES dbo.ShopImage(ShopImageId), Token UNIQUEIDENTIFIER NOT NULL UNIQUE,
 IsLogo BIT NOT NULL, ContentType NVARCHAR(20) NOT NULL CHECK(ContentType IN(N'image/jpeg',N'image/png')), Content VARBINARY(MAX) NOT NULL CHECK(DATALENGTH(Content) BETWEEN 1 AND 2097152), CreatedAt DATETIME2 NOT NULL,
 CONSTRAINT CK_ShopMedia_Kind CHECK((IsLogo=1 AND ShopImageId IS NULL) OR (IsLogo=0 AND ShopImageId IS NOT NULL))
);
CREATE UNIQUE INDEX UX_ShopMedia_Logo ON dbo.ShopMedia(ShopId) WHERE IsLogo=1;
CREATE UNIQUE INDEX UX_ShopMedia_Image ON dbo.ShopMedia(ShopImageId) WHERE ShopImageId IS NOT NULL;
CREATE TABLE dbo.RefreshSession (
 Id INT IDENTITY PRIMARY KEY, UserId INT NOT NULL REFERENCES dbo.[User](UserId), FamilyId UNIQUEIDENTIFIER NOT NULL, TokenHash VARCHAR(64) NOT NULL UNIQUE, PasswordFingerprint VARCHAR(64) NOT NULL, RoleType INT NOT NULL CHECK(RoleType BETWEEN 1 AND 4), CreatedAt DATETIME2 NOT NULL, ExpiresAt DATETIME2 NOT NULL, RevokedAt DATETIME2 NULL,
 CONSTRAINT CK_RefreshSession_Expiry CHECK(ExpiresAt>CreatedAt)
);
CREATE INDEX IX_RefreshSession_Family ON dbo.RefreshSession(FamilyId,RevokedAt);
CREATE INDEX IX_RefreshSession_User ON dbo.RefreshSession(UserId,ExpiresAt);
CREATE TABLE dbo.PushDevice (
 Id INT IDENTITY PRIMARY KEY, UserId INT NOT NULL REFERENCES dbo.[User](UserId), Token NVARCHAR(MAX) NOT NULL CHECK(DATALENGTH(Token) BETWEEN 2 AND 8192), TokenHash VARCHAR(64) NOT NULL UNIQUE, Platform NVARCHAR(20) NOT NULL CHECK(Platform IN(N'android',N'ios',N'web')), IsActive BIT NOT NULL, LastSeenAt DATETIME2 NOT NULL
);
CREATE INDEX IX_PushDevice_User ON dbo.PushDevice(UserId,IsActive);
CREATE TABLE dbo.PushDelivery (
 Id BIGINT IDENTITY PRIMARY KEY, UserNotificationId INT NOT NULL REFERENCES dbo.UserNotification(UserNotificationId) ON DELETE CASCADE, DeviceId INT NOT NULL REFERENCES dbo.PushDevice(Id), UserId INT NOT NULL REFERENCES dbo.[User](UserId), Attempts INT NOT NULL CHECK(Attempts>=0), State INT NOT NULL CHECK(State BETWEEN 0 AND 3), NextAttemptAt DATETIME2 NOT NULL, LeaseId UNIQUEIDENTIFIER NULL,
 CONSTRAINT UQ_PushDelivery UNIQUE(UserNotificationId,DeviceId)
);
CREATE INDEX IX_PushDelivery_Queue ON dbo.PushDelivery(State,NextAttemptAt,Id);
CREATE TABLE dbo.ActivityLog (
 Id BIGINT IDENTITY PRIMARY KEY, ActorUserId INT NULL, Method NVARCHAR(10) NOT NULL, Operation NVARCHAR(300) NOT NULL, StatusCode INT NOT NULL CHECK(StatusCode BETWEEN 100 AND 599), TraceId NVARCHAR(128) NOT NULL, CreatedAt DATETIME2 NOT NULL
);
CREATE INDEX IX_ActivityLog_Actor ON dbo.ActivityLog(ActorUserId,CreatedAt DESC);
CREATE TABLE dbo.CatalogProposal (
 Id INT IDENTITY PRIMARY KEY, ShopId INT NOT NULL REFERENCES dbo.Shop(ShopId), SubmittedByUserId INT NOT NULL REFERENCES dbo.[User](UserId), Kind INT NOT NULL CHECK(Kind BETWEEN 1 AND 3), CategoryId INT NULL REFERENCES dbo.ServiceCategory(ServiceCategoryId), Name NVARCHAR(200) NOT NULL, Code NVARCHAR(50) NULL, Unit NVARCHAR(50) NULL, Description NVARCHAR(1000) NOT NULL, SuggestedPrice DECIMAL(18,2) NOT NULL CHECK(SuggestedPrice>=0), State INT NOT NULL CHECK(State BETWEEN 1 AND 5), CatalogId INT NULL, ReviewedByUserId INT NULL REFERENCES dbo.[User](UserId), ReviewNote NVARCHAR(1000) NULL, CreatedAt DATETIME2 NOT NULL, ReviewedAt DATETIME2 NULL,
 CONSTRAINT CK_CatalogProposal_Kind CHECK((Kind=1 AND CategoryId IS NOT NULL AND Code IS NULL) OR (Kind IN(2,3) AND CategoryId IS NULL AND Code IS NOT NULL)),
 CONSTRAINT CK_CatalogProposal_Approved CHECK((State=3 AND CatalogId IS NOT NULL) OR (State<>3 AND CatalogId IS NULL))
);
CREATE INDEX IX_CatalogProposal_Shop ON dbo.CatalogProposal(ShopId,State,CreatedAt);
CREATE INDEX IX_CatalogProposal_State ON dbo.CatalogProposal(State,Kind,CreatedAt);
CREATE TABLE dbo.CatalogProposalEvent (
 Id INT IDENTITY PRIMARY KEY, ProposalId INT NOT NULL REFERENCES dbo.CatalogProposal(Id), ActorUserId INT NOT NULL REFERENCES dbo.[User](UserId), State INT NOT NULL CHECK(State BETWEEN 1 AND 5), Note NVARCHAR(1000) NOT NULL, CreatedAt DATETIME2 NOT NULL
);
CREATE INDEX IX_CatalogProposalEvent_Proposal ON dbo.CatalogProposalEvent(ProposalId,Id);

EXEC(N'CREATE OR ALTER TRIGGER dbo.trg_QuoteVersion_Immutable ON dbo.QuoteVersion AFTER UPDATE, DELETE AS
BEGIN SET NOCOUNT ON; THROW 51100, N''Quote versions are immutable.'',1; END;');
EXEC(N'CREATE OR ALTER TRIGGER dbo.trg_UserNotification_Push ON dbo.UserNotification AFTER INSERT AS
BEGIN SET NOCOUNT ON;
 INSERT dbo.PushDelivery(UserNotificationId,DeviceId,UserId,Attempts,State,NextAttemptAt)
 SELECT i.UserNotificationId,d.Id,i.UserId,0,0,SYSUTCDATETIME() FROM inserted i JOIN dbo.PushDevice d ON d.UserId=i.UserId AND d.IsActive=1;
END;');
EXEC(N'CREATE OR ALTER TRIGGER dbo.trg_WorkShift_Validate ON dbo.WorkShift AFTER INSERT, UPDATE AS
BEGIN SET NOCOUNT ON;
 IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WorkShift w WITH(UPDLOCK,HOLDLOCK) ON i.TechnicianId=w.TechnicianId AND i.Id<>w.Id AND w.IsCancelled=0 AND w.StartUtc<i.EndUtc AND w.EndUtc>i.StartUtc WHERE i.IsCancelled=0)
  THROW 51101,N''Overlapping work shifts.'',1;
 IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.RepairSchedule r WITH(UPDLOCK,HOLDLOCK) ON r.TechnicianId=i.TechnicianId AND r.IsCurrent=1 AND r.CancelledAt IS NULL AND r.Status IN(1,2) AND r.StartTime<i.EndUtc AND r.EndTime>i.StartUtc JOIN dbo.RepairRequest q ON q.RepairRequestId=r.RepairRequestId WHERE (i.IsCancelled=0 AND (q.ShopId<>i.ShopId OR r.StartTime<i.StartUtc OR r.EndTime>i.EndUtc)) OR i.IsCancelled=1)
  THROW 51102,N''Conflicting repair schedule.'',1;
END;');
EXEC(N'CREATE OR ALTER TRIGGER dbo.trg_RepairSchedule_WorkShift ON dbo.RepairSchedule AFTER INSERT, UPDATE AS
BEGIN SET NOCOUNT ON;
 IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.RepairRequest r ON r.RepairRequestId=i.RepairRequestId WHERE i.IsCurrent=1 AND i.CancelledAt IS NULL AND i.Status IN(1,2)
 AND EXISTS(SELECT 1 FROM dbo.WorkShift w WITH(UPDLOCK,HOLDLOCK) WHERE w.TechnicianId=i.TechnicianId AND w.IsCancelled=0 AND w.StartUtc<DATEADD(HOUR,-7,DATEADD(DAY,1,CONVERT(DATETIME2,CONVERT(DATE,DATEADD(HOUR,7,DATEADD(NANOSECOND,-100,i.EndTime)))))) AND w.EndUtc>DATEADD(HOUR,-7,CONVERT(DATETIME2,CONVERT(DATE,DATEADD(HOUR,7,i.StartTime)))))
 AND NOT EXISTS(SELECT 1 FROM dbo.WorkShift w WHERE w.TechnicianId=i.TechnicianId AND w.ShopId=r.ShopId AND w.IsCancelled=0 AND w.StartUtc<=i.StartTime AND w.EndUtc>=i.EndTime))
 THROW 51103,N''Repair schedule must fit a configured work shift.'',1;
END;');
 COMMIT TRANSACTION;
END TRY
BEGIN CATCH
 IF @@TRANCOUNT>0 ROLLBACK TRANSACTION;
 THROW;
END CATCH;
GO
-- V8 additive migration. Existing V7 orders keep fees and warranty policy at zero.
SET XACT_ABORT ON;
BEGIN TRY
 BEGIN TRANSACTION;
 IF OBJECT_ID(N'dbo.CatalogProposal',N'U') IS NULL THROW 51200,N'Requires V7 schema.',1;
 IF COL_LENGTH(N'dbo.Shop',N'TravelFee') IS NOT NULL THROW 51201,N'V8 migration already applied or schema partially changed. Inspect before retry.',1;
 EXEC(N'ALTER TABLE dbo.Shop ADD TravelFee DECIMAL(18,2) NOT NULL CONSTRAINT DF_Shop_TravelFee DEFAULT(0);');
 EXEC(N'ALTER TABLE dbo.Shop ADD CONSTRAINT CK_Shop_TravelFee CHECK(TravelFee>=0 AND TravelFee<=10000000 AND TravelFee=FLOOR(TravelFee));');
 EXEC(N'ALTER TABLE dbo.RepairRequest ADD TravelFee DECIMAL(18,2) NOT NULL CONSTRAINT DF_RepairRequest_TravelFee DEFAULT(0);');
 EXEC(N'ALTER TABLE dbo.RepairRequest ADD CONSTRAINT CK_RepairRequest_TravelFee CHECK(TravelFee>=0 AND TravelFee<=10000000 AND TravelFee=FLOOR(TravelFee));');
 EXEC(N'ALTER TABLE dbo.Invoice ADD TravelFee DECIMAL(18,2) NOT NULL CONSTRAINT DF_Invoice_TravelFee DEFAULT(0);');
 EXEC(N'ALTER TABLE dbo.Invoice ADD CONSTRAINT CK_Invoice_TravelFee CHECK(TravelFee>=0 AND TravelFee<=10000000 AND TravelFee=FLOOR(TravelFee));');
 EXEC(N'ALTER TABLE dbo.RepairRequest ADD PlatformFee DECIMAL(18,2) NOT NULL CONSTRAINT DF_RepairRequest_PlatformFee DEFAULT(0);');
 EXEC(N'ALTER TABLE dbo.RepairRequest ADD CONSTRAINT CK_RepairRequest_PlatformFee CHECK(PlatformFee>=0 AND PlatformFee<=10000000 AND PlatformFee=FLOOR(PlatformFee));');
 EXEC(N'ALTER TABLE dbo.Invoice ADD PlatformFee DECIMAL(18,2) NOT NULL CONSTRAINT DF_Invoice_PlatformFee DEFAULT(0);');
 EXEC(N'ALTER TABLE dbo.Invoice ADD CONSTRAINT CK_Invoice_PlatformFee CHECK(PlatformFee>=0 AND PlatformFee<=10000000 AND PlatformFee=FLOOR(PlatformFee));');
 EXEC(N'ALTER TABLE dbo.RepairRequest ADD CONSTRAINT CK_RepairRequest_TravelMethod CHECK(RepairMethod=1 OR TravelFee=0);');
 EXEC(N'ALTER TABLE dbo.ShopService ADD WarrantyDays INT NOT NULL CONSTRAINT DF_ShopService_WarrantyDays DEFAULT(0), WarrantyTerms NVARCHAR(2000) NULL;');
 EXEC(N'ALTER TABLE dbo.ShopService ADD CONSTRAINT CK_ShopService_WarrantyPolicy CHECK(WarrantyDays BETWEEN 0 AND 3650 AND (WarrantyDays=0 OR (WarrantyTerms IS NOT NULL AND LEN(LTRIM(RTRIM(WarrantyTerms)))>0)));');
 EXEC(N'ALTER TABLE dbo.ShopRepairItem ADD WarrantyDays INT NOT NULL CONSTRAINT DF_ShopRepairItem_WarrantyDays DEFAULT(0), WarrantyTerms NVARCHAR(2000) NULL;');
 EXEC(N'ALTER TABLE dbo.ShopRepairItem ADD CONSTRAINT CK_ShopRepairItem_WarrantyPolicy CHECK(WarrantyDays BETWEEN 0 AND 3650 AND (WarrantyDays=0 OR (WarrantyTerms IS NOT NULL AND LEN(LTRIM(RTRIM(WarrantyTerms)))>0)));');
 EXEC(N'ALTER TABLE dbo.ShopRepairPart ADD WarrantyDays INT NOT NULL CONSTRAINT DF_ShopRepairPart_WarrantyDays DEFAULT(0), WarrantyTerms NVARCHAR(2000) NULL;');
 EXEC(N'ALTER TABLE dbo.ShopRepairPart ADD CONSTRAINT CK_ShopRepairPart_WarrantyPolicy CHECK(WarrantyDays BETWEEN 0 AND 3650 AND (WarrantyDays=0 OR (WarrantyTerms IS NOT NULL AND LEN(LTRIM(RTRIM(WarrantyTerms)))>0)));');
 EXEC(N'ALTER TABLE dbo.QuoteDetail ADD WarrantyDays INT NOT NULL CONSTRAINT DF_QuoteDetail_WarrantyDays DEFAULT(0), WarrantyTerms NVARCHAR(2000) NULL;');
 EXEC(N'ALTER TABLE dbo.QuoteDetail ADD CONSTRAINT CK_QuoteDetail_WarrantyPolicy CHECK(WarrantyDays BETWEEN 0 AND 3650 AND (WarrantyDays=0 OR (WarrantyTerms IS NOT NULL AND LEN(LTRIM(RTRIM(WarrantyTerms)))>0)));');
 EXEC(N'ALTER TABLE dbo.Warranty ADD QuoteDetailId INT NULL CONSTRAINT FK_Warranty_QuoteDetail REFERENCES dbo.QuoteDetail(QuoteDetailId);');
 EXEC(N'CREATE UNIQUE INDEX UX_Warranty_QuoteDetail ON dbo.Warranty(QuoteDetailId) WHERE QuoteDetailId IS NOT NULL;');
 EXEC(N'ALTER TABLE dbo.WarrantyRequest ADD TechnicianId INT NULL CONSTRAINT FK_WarrantyRequest_Technician REFERENCES dbo.TechnicianProfile(TechnicianId);');
 EXEC(N'ALTER TABLE dbo.WarrantyRequest ADD CONSTRAINT CK_WarrantyRequest_Status_V8 CHECK(Status BETWEEN 1 AND 7);');
 EXEC(N'CREATE UNIQUE INDEX UX_WarrantyRequest_OneOpen ON dbo.WarrantyRequest(WarrantyId) WHERE Status>=1 AND Status<=4;');
 EXEC(N'CREATE INDEX IX_WarrantyRequest_Technician ON dbo.WarrantyRequest(TechnicianId,Status);');
 EXEC(N'CREATE TABLE dbo.PlatformFeeSetting(
 Id INT NOT NULL CONSTRAINT PK_PlatformFeeSetting PRIMARY KEY CONSTRAINT CK_PlatformFeeSetting_Id CHECK(Id=1),
 Amount DECIMAL(18,2) NOT NULL CONSTRAINT CK_PlatformFeeSetting_Amount CHECK(Amount>=0 AND Amount<=10000000 AND Amount=FLOOR(Amount)),
 UpdatedByUserId INT NOT NULL CONSTRAINT FK_PlatformFeeSetting_User REFERENCES dbo.[User](UserId),
 UpdatedAt DATETIME2 NOT NULL);');
 EXEC(N'CREATE TABLE dbo.PlatformFeeSettlement(
 InvoiceId INT NOT NULL CONSTRAINT PK_PlatformFeeSettlement PRIMARY KEY CONSTRAINT FK_PlatformFeeSettlement_Invoice REFERENCES dbo.Invoice(InvoiceId),
 Amount DECIMAL(18,2) NOT NULL CONSTRAINT CK_PlatformFeeSettlement_Amount CHECK(Amount>0 AND Amount<=10000000),
 Reference NVARCHAR(100) NOT NULL CONSTRAINT UQ_PlatformFeeSettlement_Reference UNIQUE,
 ConfirmedByUserId INT NOT NULL CONSTRAINT FK_PlatformFeeSettlement_User REFERENCES dbo.[User](UserId),
 ConfirmedAt DATETIME2 NOT NULL);');
 COMMIT TRANSACTION;
 PRINT N'FixNear: cấu trúc V8/V9 đã được tạo; tiếp tục cấu trúc V13.';
END TRY
BEGIN CATCH
 IF @@TRANCOUNT>0 ROLLBACK TRANSACTION;
 THROW;
END CATCH;
GO

-- V13: bổ sung nghiệp vụ bảo hành (tích hợp sẵn từ migration 06).
SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;
    IF COL_LENGTH('dbo.RepairSchedule','CustomerConfirmedAt') IS NULL
       OR COL_LENGTH('dbo.WarrantyRequest','TechnicianId') IS NULL
       OR COL_LENGTH('dbo.Warranty','QuoteDetailId') IS NULL
       OR OBJECT_ID('dbo.WorkShift','U') IS NULL
        THROW 51300, N'Cần database V9/V12 đã có V8 warranty và V9 schedule.', 1;
    IF OBJECT_ID('dbo.WarrantySchedule','U') IS NOT NULL OR COL_LENGTH('dbo.WarrantyRequest','RepairMethod') IS NOT NULL
        THROW 51300, N'V13 đã được áp dụng hoặc schema đã thay đổi; kiểm tra trước khi chạy lại.', 1;

    -- Null trên hồ sơ cũ: không tự gán hình thức, kết quả kiểm tra hoặc xác nhận của khách.
    ALTER TABLE dbo.WarrantyRequest ADD
        RepairMethod INT NULL,
        AddressId INT NULL,
        InspectionCovered BIT NULL,
        InspectionNote NVARCHAR(500) NULL,
        InspectedAt DATETIME2 NULL,
        CustomerAccepted BIT NULL,
        CustomerFeedback NVARCHAR(500) NULL,
        CustomerRespondedAt DATETIME2 NULL;
    EXEC(N'ALTER TABLE dbo.WarrantyRequest ADD CONSTRAINT FK_WarrantyRequest_Address
        FOREIGN KEY (AddressId) REFERENCES dbo.Address(AddressId);
        ALTER TABLE dbo.WarrantyRequest ADD CONSTRAINT CK_WarrantyRequest_Method_V13 CHECK
        ((RepairMethod IS NULL AND AddressId IS NULL) OR
         (RepairMethod IS NOT NULL AND ((RepairMethod=1 AND AddressId IS NOT NULL) OR (RepairMethod=2 AND AddressId IS NULL))));
        ALTER TABLE dbo.WarrantyRequest ADD CONSTRAINT CK_WarrantyRequest_Inspection_V13 CHECK
        ((InspectionCovered IS NULL AND InspectedAt IS NULL AND InspectionNote IS NULL) OR
         (InspectionCovered IS NOT NULL AND InspectedAt IS NOT NULL AND InspectionNote IS NOT NULL));
        ALTER TABLE dbo.WarrantyRequest ADD CONSTRAINT CK_WarrantyRequest_Feedback_V13 CHECK
        ((CustomerAccepted IS NULL AND CustomerRespondedAt IS NULL AND CustomerFeedback IS NULL) OR
         (CustomerAccepted IS NOT NULL AND CustomerRespondedAt IS NOT NULL));');

    EXEC(N'CREATE TABLE dbo.WarrantySchedule (
        WarrantyScheduleId INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_WarrantySchedule PRIMARY KEY,
        WarrantyRequestId INT NOT NULL CONSTRAINT FK_WarrantySchedule_Request REFERENCES dbo.WarrantyRequest(WarrantyRequestId),
        TechnicianId INT NOT NULL CONSTRAINT FK_WarrantySchedule_Technician REFERENCES dbo.TechnicianProfile(TechnicianId),
        StartTime DATETIME2 NOT NULL,
        EndTime DATETIME2 NOT NULL,
        CreatedAt DATETIME2 NOT NULL,
        CreatedByUserId INT NOT NULL CONSTRAINT FK_WarrantySchedule_User REFERENCES dbo.[User](UserId),
        CustomerConfirmedAt DATETIME2 NULL,
        CancelledAt DATETIME2 NULL,
        CancelReason NVARCHAR(500) NULL,
        CompletedAt DATETIME2 NULL,
        IsCurrent BIT NOT NULL,
        CONSTRAINT CK_WarrantySchedule_Time CHECK (EndTime>StartTime),
        CONSTRAINT CK_WarrantySchedule_Lifecycle CHECK (
            (IsCurrent=1 AND CancelledAt IS NULL AND CompletedAt IS NULL AND CancelReason IS NULL) OR
            (IsCurrent=0 AND ((CancelledAt IS NOT NULL AND CompletedAt IS NULL AND CancelReason IS NOT NULL) OR
             (CancelledAt IS NULL AND CompletedAt IS NOT NULL AND CustomerConfirmedAt IS NOT NULL AND CancelReason IS NULL))))
    );
    CREATE UNIQUE INDEX UX_WarrantySchedule_Current ON dbo.WarrantySchedule(WarrantyRequestId) WHERE IsCurrent=1;
    CREATE INDEX IX_WarrantySchedule_Tech_Time ON dbo.WarrantySchedule(TechnicianId,StartTime,EndTime);');

    -- Ràng buộc chéo ở DB để tránh lỗi tranh chấp đồng thời hoặc đường ghi khác.
    EXEC(N'CREATE OR ALTER TRIGGER dbo.trg_WarrantySchedule_Validate ON dbo.WarrantySchedule AFTER INSERT, UPDATE AS
    BEGIN
        SET NOCOUNT ON;
        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantyRequest r ON r.WarrantyRequestId=i.WarrantyRequestId
           WHERE i.IsCurrent=1 AND (r.TechnicianId IS NULL OR r.TechnicianId<>i.TechnicianId OR r.Status NOT IN(2,3)))
            THROW 51301,N''Warranty assignment invalid.'',1;
        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantySchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.TechnicianId=i.TechnicianId AND s.WarrantyScheduleId<>i.WarrantyScheduleId AND s.IsCurrent=1
           AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime WHERE i.IsCurrent=1)
           OR EXISTS(SELECT 1 FROM inserted i JOIN dbo.RepairSchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.TechnicianId=i.TechnicianId AND s.IsCurrent=1 AND s.CancelledAt IS NULL AND s.Status IN(1,2)
           AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime WHERE i.IsCurrent=1)
            THROW 51302,N''Overlapping technician appointment.'',1;
        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantyRequest r ON r.WarrantyRequestId=i.WarrantyRequestId
           JOIN dbo.Warranty w ON w.WarrantyId=r.WarrantyId JOIN dbo.RepairRequest q ON q.RepairRequestId=w.RepairRequestId
           WHERE i.IsCurrent=1 AND NOT EXISTS(SELECT 1 FROM dbo.WorkShift s WITH(UPDLOCK,HOLDLOCK)
             WHERE s.TechnicianId=i.TechnicianId AND s.ShopId=q.ShopId AND s.IsCancelled=0 AND s.StartUtc<=i.StartTime AND s.EndUtc>=i.EndTime))
            THROW 51303,N''Warranty appointment must fit work shift.'',1;
        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantyRequest r ON r.WarrantyRequestId=i.WarrantyRequestId
           JOIN dbo.WarrantyRequest r2 ON r.CustomerId=r2.CustomerId JOIN dbo.WarrantySchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.WarrantyRequestId=r2.WarrantyRequestId AND s.WarrantyScheduleId<>i.WarrantyScheduleId AND s.IsCurrent=1
           AND s.CustomerConfirmedAt IS NOT NULL AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime
           WHERE i.IsCurrent=1 AND i.CustomerConfirmedAt IS NOT NULL)
           OR EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantyRequest r ON r.WarrantyRequestId=i.WarrantyRequestId
           JOIN dbo.RepairRequest q ON q.CustomerId=r.CustomerId JOIN dbo.RepairSchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.RepairRequestId=q.RepairRequestId AND s.IsCurrent=1 AND s.CancelledAt IS NULL AND s.Status IN(1,2)
           AND s.CustomerConfirmedAt IS NOT NULL AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime
           WHERE i.IsCurrent=1 AND i.CustomerConfirmedAt IS NOT NULL)
            THROW 51304,N''Overlapping customer appointment.'',1;
    END;');

    EXEC(N'CREATE OR ALTER TRIGGER dbo.trg_RepairSchedule_WarrantyOverlap ON dbo.RepairSchedule AFTER INSERT, UPDATE AS
    BEGIN
        SET NOCOUNT ON;
        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantySchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.TechnicianId=i.TechnicianId AND s.IsCurrent=1 AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime
           WHERE i.IsCurrent=1 AND i.CancelledAt IS NULL AND i.Status IN(1,2))
            THROW 51302,N''Overlapping technician warranty appointment.'',1;
        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.RepairRequest q ON q.RepairRequestId=i.RepairRequestId
           JOIN dbo.WarrantyRequest r ON r.CustomerId=q.CustomerId JOIN dbo.WarrantySchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.WarrantyRequestId=r.WarrantyRequestId AND s.IsCurrent=1 AND s.CustomerConfirmedAt IS NOT NULL
           AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime
           WHERE i.IsCurrent=1 AND i.CancelledAt IS NULL AND i.Status IN(1,2) AND i.CustomerConfirmedAt IS NOT NULL)
            THROW 51304,N''Overlapping customer warranty appointment.'',1;
    END;');

    EXEC(N'CREATE OR ALTER TRIGGER dbo.trg_WorkShift_WarrantyCoverage ON dbo.WorkShift AFTER UPDATE, DELETE AS
    BEGIN
        SET NOCOUNT ON;
        IF EXISTS(SELECT 1 FROM deleted d JOIN dbo.WarrantySchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.TechnicianId=d.TechnicianId AND s.IsCurrent=1 AND s.StartTime<d.EndUtc AND s.EndTime>d.StartUtc
           JOIN dbo.WarrantyRequest r ON r.WarrantyRequestId=s.WarrantyRequestId
           JOIN dbo.Warranty w ON w.WarrantyId=r.WarrantyId JOIN dbo.RepairRequest q ON q.RepairRequestId=w.RepairRequestId
           WHERE NOT EXISTS(SELECT 1 FROM dbo.WorkShift x WITH(UPDLOCK,HOLDLOCK)
             WHERE x.TechnicianId=s.TechnicianId AND x.ShopId=q.ShopId AND x.IsCancelled=0 AND x.StartUtc<=s.StartTime AND x.EndUtc>=s.EndTime))
            THROW 51305,N''Work shift still covers an active warranty appointment.'',1;
    END;');
    COMMIT TRANSACTION;
    PRINT N'FixNear V13: nâng cấp thành công.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT>0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

/* FixNear V18: chatbot Customer - nâng cấp từ schema V16/V17 (71 bảng).
   Sao lưu DB, dừng BE trước khi chạy. Không xóa hoặc cập nhật dữ liệu cũ. */
USE FixNearDB;
GO
SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;
    IF OBJECT_ID(N'dbo.WarrantySchedule', N'U') IS NULL OR COL_LENGTH(N'dbo.ReviewImage', N'Content') IS NULL
       OR COL_LENGTH(N'dbo.ReviewImage', N'ContentType') IS NULL
        THROW 51800, N'Cần schema V16/V17 trước khi nâng cấp chatbot.', 1;
    IF OBJECT_ID(N'dbo.AiConversation', N'U') IS NOT NULL OR OBJECT_ID(N'dbo.AiMessage', N'U') IS NOT NULL
       OR OBJECT_ID(N'dbo.AiToolExecution', N'U') IS NOT NULL
        THROW 51801, N'Đã có bảng chatbot. Kiểm tra schema trước khi chạy lại.', 1;

    CREATE TABLE dbo.AiConversation (
        AiConversationId INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_AiConversation PRIMARY KEY,
        UserId INT NOT NULL,
        Title NVARCHAR(100) NOT NULL,
        CreatedAt DATETIME2 NOT NULL,
        UpdatedAt DATETIME2 NOT NULL,
        Revision INT NOT NULL CONSTRAINT DF_AiConversation_Revision DEFAULT(0),
        CONSTRAINT CK_AiConversation_Revision CHECK (Revision >= 0),
        CONSTRAINT FK_AiConversation_User FOREIGN KEY (UserId) REFERENCES dbo.[User](UserId)
    );
    CREATE INDEX IX_AiConversation_UserId_UpdatedAt_AiConversationId
        ON dbo.AiConversation(UserId, UpdatedAt, AiConversationId);

    CREATE TABLE dbo.AiMessage (
        AiMessageId INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_AiMessage PRIMARY KEY,
        AiConversationId INT NOT NULL,
        Role INT NOT NULL,
        Content NVARCHAR(4000) NOT NULL,
        ResultJson NVARCHAR(MAX) NULL,
        CreatedAt DATETIME2 NOT NULL,
        CONSTRAINT CK_AiMessage_Role CHECK (Role IN (1, 2)),
        CONSTRAINT FK_AiMessage_Conversation FOREIGN KEY (AiConversationId)
            REFERENCES dbo.AiConversation(AiConversationId) ON DELETE CASCADE
    );
    CREATE INDEX IX_AiMessage_AiConversationId_AiMessageId
        ON dbo.AiMessage(AiConversationId, AiMessageId);

    CREATE TABLE dbo.AiToolExecution (
        AiToolExecutionId INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_AiToolExecution PRIMARY KEY,
        AiMessageId INT NOT NULL,
        ToolName NVARCHAR(50) NOT NULL,
        Status NVARCHAR(20) NOT NULL,
        DurationMs INT NOT NULL,
        CreatedAt DATETIME2 NOT NULL,
        CONSTRAINT CK_AiToolExecution_Duration CHECK (DurationMs >= 0),
        CONSTRAINT FK_AiToolExecution_Message FOREIGN KEY (AiMessageId)
            REFERENCES dbo.AiMessage(AiMessageId) ON DELETE CASCADE
    );
    CREATE INDEX IX_AiToolExecution_AiMessageId ON dbo.AiToolExecution(AiMessageId);
    COMMIT TRANSACTION;
    PRINT N'FixNear V18: tạo 3 bảng chatbot thành công.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

-- Kiểm tra cấu trúc cuối cùng. Chỉ seed sau khi nhận kết quả 74 bảng.
IF (SELECT COUNT(*) FROM sys.tables WHERE is_ms_shipped=0) <> 74
   OR OBJECT_ID(N'dbo.WarrantySchedule', N'U') IS NULL
   OR COL_LENGTH(N'dbo.WarrantyRequest', N'CustomerRespondedAt') IS NULL
   OR COL_LENGTH(N'dbo.ReviewImage', N'Content') IS NULL
   OR COL_LENGTH(N'dbo.ReviewImage', N'ContentType') IS NULL
   OR OBJECT_ID(N'dbo.AiConversation', N'U') IS NULL
   OR OBJECT_ID(N'dbo.AiMessage', N'U') IS NULL
   OR OBJECT_ID(N'dbo.AiToolExecution', N'U') IS NULL
    THROW 51310, N'Cấu trúc V18 chưa hoàn chỉnh. Kiểm tra lỗi trước khi seed.', 1;
ELSE
BEGIN
    SELECT COUNT(*) AS TotalTables FROM sys.tables WHERE is_ms_shipped=0;
    SELECT name AS WarrantyTrigger FROM sys.triggers
    WHERE name IN (N'trg_WarrantySchedule_Validate', N'trg_RepairSchedule_WarrantyOverlap', N'trg_WorkShift_WarrantyCoverage');
    PRINT N'FixNear V19: cấu trúc đã sẵn sàng. Chạy DataFixNear_V19.sql trong cửa sổ SSMS mới.';
END;
GO
SET NOEXEC OFF;
GO

-- CURRENT: retire work shifts
-- Bỏ nghiệp vụ ca, giữ dữ liệu cũ và các kiểm tra trùng lịch sửa chữa/bảo hành.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
DROP TRIGGER IF EXISTS dbo.trg_RepairSchedule_WorkShift;
DROP TRIGGER IF EXISTS dbo.trg_WorkShift_WarrantyCoverage;
COMMIT;
GO
CREATE OR ALTER TRIGGER dbo.trg_WarrantySchedule_Validate ON dbo.WarrantySchedule AFTER INSERT, UPDATE AS
    BEGIN
        SET NOCOUNT ON;
        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantyRequest r ON r.WarrantyRequestId=i.WarrantyRequestId
           WHERE i.IsCurrent=1 AND (r.TechnicianId IS NULL OR r.TechnicianId<>i.TechnicianId OR r.Status NOT IN(2,3)))
            THROW 51301,N'Warranty assignment invalid.',1;
        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantySchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.TechnicianId=i.TechnicianId AND s.WarrantyScheduleId<>i.WarrantyScheduleId AND s.IsCurrent=1
           AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime WHERE i.IsCurrent=1)
           OR EXISTS(SELECT 1 FROM inserted i JOIN dbo.RepairSchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.TechnicianId=i.TechnicianId AND s.IsCurrent=1 AND s.CancelledAt IS NULL AND s.Status IN(1,2)
           AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime WHERE i.IsCurrent=1)
            THROW 51302,N'Overlapping technician appointment.',1;

        IF EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantyRequest r ON r.WarrantyRequestId=i.WarrantyRequestId
           JOIN dbo.WarrantyRequest r2 ON r.CustomerId=r2.CustomerId JOIN dbo.WarrantySchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.WarrantyRequestId=r2.WarrantyRequestId AND s.WarrantyScheduleId<>i.WarrantyScheduleId AND s.IsCurrent=1
           AND s.CustomerConfirmedAt IS NOT NULL AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime
           WHERE i.IsCurrent=1 AND i.CustomerConfirmedAt IS NOT NULL)
           OR EXISTS(SELECT 1 FROM inserted i JOIN dbo.WarrantyRequest r ON r.WarrantyRequestId=i.WarrantyRequestId
           JOIN dbo.RepairRequest q ON q.CustomerId=r.CustomerId JOIN dbo.RepairSchedule s WITH(UPDLOCK,HOLDLOCK)
           ON s.RepairRequestId=q.RepairRequestId AND s.IsCurrent=1 AND s.CancelledAt IS NULL AND s.Status IN(1,2)
           AND s.CustomerConfirmedAt IS NOT NULL AND s.StartTime<i.EndTime AND s.EndTime>i.StartTime
           WHERE i.IsCurrent=1 AND i.CustomerConfirmedAt IS NOT NULL)
            THROW 51304,N'Overlapping customer appointment.',1;
    END;
GO
