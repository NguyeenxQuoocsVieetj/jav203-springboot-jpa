use master;
GO 

IF EXISTS (SELECT name FROM sys.databases WHERE name = 'PS48341_NguyenQuocViet_ASM1')
BEGIN
    ALTER DATABASE PS48341_NguyenQuocViet_ASM1 SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE PS48341_NguyenQuocViet_ASM1;
END
GO

CREATE DATABASE PS48341_NguyenQuocViet_ASM1;
GO

USE PS48341_NguyenQuocViet_ASM1;
GO 

CREATE TABLE ConsultationCategories (
    Id NVARCHAR(20) NOT NULL,
    Name NVARCHAR(100) NOT NULL,
    CONSTRAINT PK_ConsultationCategories PRIMARY KEY (Id)
);
GO

CREATE TABLE Consultants (
    Id INT IDENTITY(1,1) NOT NULL,
    FullName NVARCHAR(100) NOT NULL,
    Email NVARCHAR(100) NULL,
    Specialty NVARCHAR(100) NULL,
    Active BIT NOT NULL DEFAULT 1,
    CONSTRAINT PK_Consultants PRIMARY KEY (Id)
);
GO

CREATE TABLE ConsultationPackages (
    Id INT IDENTITY(1,1) NOT NULL,
    Name NVARCHAR(150) NOT NULL,
    Price FLOAT NOT NULL,
    Duration INT NOT NULL,
    Image NVARCHAR(255) NULL,
    Description NVARCHAR(500) NULL,
    Active BIT NOT NULL DEFAULT 1,
    CategoryId NVARCHAR(20) NOT NULL,
    ConsultantId INT NULL,
    CONSTRAINT PK_ConsultationPackages PRIMARY KEY (Id),
    CONSTRAINT FK_ConsultationPackages_ConsultationCategories FOREIGN KEY (CategoryId) REFERENCES ConsultationCategories(Id),
    CONSTRAINT FK_ConsultationPackages_Consultants FOREIGN KEY (ConsultantId) REFERENCES Consultants(Id)
);
GO

CREATE TABLE Accounts (
    Username NVARCHAR(50) NOT NULL,
    Password NVARCHAR(100) NOT NULL,
    Fullname NVARCHAR(100) NOT NULL,
    Email NVARCHAR(100) NOT NULL,
    Role NVARCHAR(20) NOT NULL,
    Active BIT NOT NULL DEFAULT 1,
    CONSTRAINT PK_Accounts PRIMARY KEY (Username),
    CONSTRAINT CK_Accounts_Role CHECK (Role IN (N'ADMIN', N'CONSULTANT', N'STUDENT'))
);
GO

CREATE TABLE Bookings (
    Id BIGINT IDENTITY(1,1) NOT NULL,
    Username NVARCHAR(50) NOT NULL,
    BookingDate DATE NOT NULL DEFAULT CAST(GETDATE() AS DATE),
    Status NVARCHAR(30) NOT NULL DEFAULT N'NEW',
    Note NVARCHAR(255) NULL,
    AttachmentFileName NVARCHAR(255) NULL,
    AttachmentOriginalName NVARCHAR(255) NULL,
    CONSTRAINT PK_Bookings PRIMARY KEY (Id),
    CONSTRAINT FK_Bookings_Accounts FOREIGN KEY (Username) REFERENCES Accounts(Username),
    CONSTRAINT CK_Bookings_Status CHECK (Status IN (N'NEW', N'CONFIRMED', N'DONE', N'CANCELLED'))
);
GO

CREATE TABLE BookingDetails (
    Id BIGINT IDENTITY(1,1) NOT NULL,
    BookingId BIGINT NOT NULL,
    PackageId INT NOT NULL,
    ConsultantId INT NOT NULL,
    Price FLOAT NOT NULL,
    PreferredDate DATE NOT NULL,
    PreferredTime NVARCHAR(20) NOT NULL,
    Paid BIT NOT NULL DEFAULT 0,
    CONSTRAINT PK_BookingDetails PRIMARY KEY (Id),
    CONSTRAINT FK_BookingDetails_Bookings FOREIGN KEY (BookingId) REFERENCES Bookings(Id),
    CONSTRAINT FK_BookingDetails_ConsultationPackages FOREIGN KEY (PackageId) REFERENCES ConsultationPackages(Id),
    CONSTRAINT FK_BookingDetails_Consultants FOREIGN KEY (ConsultantId) REFERENCES Consultants(Id)
);
GO

INSERT INTO ConsultationCategories (Id, Name) VALUES
(N'STUDY', N'Tư vấn học tập'),
(N'CAREER', N'Định hướng nghề nghiệp'),
(N'SKILL', N'Kỹ năng nghề nghiệp');
GO

INSERT INTO Consultants (FullName, Email, Specialty, Active) VALUES
(N'Nguyễn Minh Anh', N'minhanh@careerpath.edu.vn', N'Định hướng nghề nghiệp', 1),
(N'Trần Quốc Huy', N'quochuy@careerpath.edu.vn', N'Lập trình và Công nghệ thông tin', 1),
(N'Lê Thu Hà', N'thuha@careerpath.edu.vn', N'Kỹ năng phỏng vấn và CV', 1),
(N'Phạm Đức Long', N'duclong@careerpath.edu.vn', N'Lộ trình học tập', 1),
(N'Vũ Hải Yến', N'haiyen@careerpath.edu.vn', N'Tạm nghỉ', 0);
GO

INSERT INTO ConsultationPackages (Name, Price, Duration, Image, Description, Active, CategoryId, ConsultantId) VALUES
(N'Tư vấn chọn ngành học', 300000, 60, N'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRChFUHAQZ62vKVwUDb4HJ2gVLDUmrA424n8Imr01zBGQ&s=10', N'Phân tích sở thích và năng lực để chọn ngành phù hợp.', 1, N'STUDY', 4),
(N'Định hướng nghề IT', 500000, 90, N'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcShu8fdbh9rPM4U4lllRVkO-uM9Zlbz23VDyQ5nEnD4IQ&s=10', N'Lộ trình nghề nghiệp cho sinh viên ngành công nghệ thông tin.', 1, N'CAREER', 2),
(N'Chuẩn bị CV và phỏng vấn', 400000, 60, N'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcQZg92HiMyf3O5E28sTpcvdAIYx-24Uo6OEALVITdo0Vw&s=10', N'Viết CV ấn tượng và luyện phỏng vấn thực tế.', 1, N'SKILL', 3),
(N'Lập lộ trình học Lập trình Web', 600000, 120, N'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcQv_ihV9wtJO3FXPtd037VOqiWKpp2YwuMC41RYiHU0ig&s=10', N'Xây dựng kế hoạch học Java, Spring và Web theo từng giai đoạn.', 1, N'STUDY', 2),
(N'Xây dựng thương hiệu cá nhân', 350000, 60, N'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcSQ1kL2b8DAAhs-nNk8UMpKSWEGZJa4UnDfzuVRxoG7IA&s=10', N'Tạo hồ sơ LinkedIn và định vị bản thân với nhà tuyển dụng.', 1, N'SKILL', 1),
(N'Định hướng du học', 800000, 90, N'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcQ15pZZx5CVpAcOjxZorjg3NnlqKfaiAJIkFyKfsYsNKw&s=10', N'Tư vấn chương trình, học bổng và chuẩn bị hồ sơ du học.', 1, N'CAREER', 1),
(N'Gói cũ đã ngừng', 200000, 45, NULL, N'Gói đã ngừng cung cấp, dùng để kiểm tra lọc trạng thái.', 0, N'CAREER', 5);
GO

INSERT INTO Accounts (Username, Password, Fullname, Email, Role, Active) VALUES
(N'admin', N'$2a$10$V1IiFTAWOMt9ZddSGz0acOtyVyVbIU2lTMBNeYf061Y4C5ZjQNl0e', N'Quản trị viên', N'admin@careerpath.edu.vn', N'ADMIN', 1),
(N'minhanh', N'$2a$10$rzUsq04GBP95ptkDBPWc9ObfoAl5FpigTAffMKHGXPtQ.gDBnlVIu', N'Nguyễn Minh Anh', N'minhanh@careerpath.edu.vn', N'CONSULTANT', 1),
(N'sv01', N'$2a$10$A5XJJbWgUjezqJqC//86ZOYSj40Ezh74QrjY3qvuiZzESYyN3GH5y', N'Nguyễn Văn An', N'sv01@example.com', N'STUDENT', 1),
(N'sv02', N'$2a$10$n/XojH12Nwi6Yn1vFnt/EO/LykaxE/IxHaLAzX4gWlFYsxE.J/Fbe', N'Trần Thị Bình', N'sv02@example.com', N'STUDENT', 1);
GO

INSERT INTO Bookings (Username, BookingDate, Status, Note) VALUES
(N'sv01', '2026-11-20', N'DONE', N'Muốn tìm hiểu ngành CNTT'),
(N'sv01', '2026-12-01', N'CONFIRMED', NULL),
(N'sv02', '2026-12-03', N'NEW', N'Cần sửa CV trước khi phỏng vấn'),
(N'sv02', '2026-12-05', N'CANCELLED', NULL);
GO

INSERT INTO BookingDetails (BookingId, PackageId, ConsultantId, Price, PreferredDate, PreferredTime, Paid) VALUES
(1, 2, 2, 500000, '2026-11-25', N'08:00 - 10:00', 1),
(2, 4, 4, 600000, '2026-12-10', N'13:30 - 15:30', 1),
(2, 1, 4, 300000, '2026-12-12', N'10:00 - 12:00', 0),
(3, 3, 3, 400000, '2026-12-15', N'15:30 - 17:30', 0),
(4, 6, 1, 800000, '2026-12-18', N'08:00 - 10:00', 0);
GO
