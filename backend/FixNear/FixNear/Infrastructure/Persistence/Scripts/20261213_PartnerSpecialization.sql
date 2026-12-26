-- Bổ sung nullable, không thay đổi dữ liệu hồ sơ cũ. Có thể chạy lại an toàn.
IF COL_LENGTH('dbo.PartnerRequest', 'SpecializationProposalJson') IS NULL
    ALTER TABLE dbo.PartnerRequest ADD SpecializationProposalJson nvarchar(max) NULL;
