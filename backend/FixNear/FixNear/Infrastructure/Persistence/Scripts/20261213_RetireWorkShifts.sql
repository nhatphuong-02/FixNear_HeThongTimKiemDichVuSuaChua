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
