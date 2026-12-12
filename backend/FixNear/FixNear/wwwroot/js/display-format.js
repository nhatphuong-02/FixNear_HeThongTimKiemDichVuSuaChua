/* Hiển thị tiếng Việt dùng chung. Chỉ định dạng ở lớp giao diện;
   không sửa dữ liệu gốc, khóa liên kết, enum hoặc giá trị gửi API. */
(() => {
    'use strict';

    const labels = {
    "id": "Bản ghi liên quan",
    "shopId": "Cửa hàng",
    "serviceId": "Dịch vụ",
    "categoryId": "Danh mục",
    "serviceCategoryId": "Danh mục",
    "repairRequestId": "Yêu cầu sửa chữa",
    "assignmentId": "Công việc",
    "technicianId": "Kỹ thuật viên",
    "addressId": "Địa chỉ",
    "conversationId": "Hội thoại",
    "invoiceId": "Hóa đơn",
    "quoteId": "Báo giá",
    "paymentId": "Thanh toán",
    "shopServiceId": "Dịch vụ cửa hàng",
    "servicePriceId": "Mức giá",
    "repairItemId": "Hạng mục",
    "repairPartId": "Linh kiện",
    "shopRepairItemId": "Hạng mục cửa hàng",
    "shopRepairPartId": "Linh kiện cửa hàng",
    "shopMemberId": "Thành viên",
    "technicianShopId": "Kỹ thuật viên cửa hàng",
    "invitationId": "Lời mời",
    "imageId": "Ảnh",
    "attachmentId": "Tệp ảnh",
    "messageAttachmentId": "Tệp ảnh",
    "userId": "Người dùng",
    "keyword": "Từ khóa",
    "page": "Trang",
    "pageSize": "Số bản ghi mỗi trang",
    "fullName": "Họ và tên",
    "email": "Email",
    "phone": "Số điện thoại",
    "description": "Nội dung",
    "addressLine": "Địa chỉ cụ thể",
    "provinceId": "Tỉnh/thành",
    "wardId": "Phường/xã",
    "provinceName": "Tỉnh/thành phố",
    "wardName": "Phường/xã",
    "recipientName": "Người liên hệ",
    "recipientPhone": "Số điện thoại liên hệ",
    "shopName": "Cửa hàng",
    "serviceName": "Tên dịch vụ",
    "categoryName": "Danh mục",
    "status": "Trạng thái",
    "repairMethod": "Hình thức sửa chữa",
    "paymentMethod": "Phương thức thanh toán",
    "preferredDate": "Ngày mong muốn",
    "preferredTimeFrom": "Từ giờ",
    "preferredTimeTo": "Đến giờ",
    "latitude": "Vĩ độ",
    "longitude": "Kinh độ",
    "radiusKm": "Bán kính (km)",
    "from": "Từ ngày",
    "to": "Đến ngày",
    "content": "Nội dung",
    "message": "Thông báo",
    "rating": "Điểm đánh giá",
    "quantity": "Số lượng",
    "price": "Giá",
    "unitPrice": "Đơn giá",
    "totalAmount": "Tổng tiền",
    "createdAt": "Ngày tạo",
    "updatedAt": "Cập nhật",
    "isActive": "Còn hiệu lực / hoạt động",
    "isRead": "Đã đọc",
    "password": "Mật khẩu",
    "currentPassword": "Mật khẩu hiện tại",
    "newPassword": "Mật khẩu mới",
    "otp": "Mã OTP",
    "newEmail": "Email mới",
    "newPhone": "Điện thoại mới",
    "bankBin": "Mã BIN ngân hàng",
    "bankAccountNo": "Số tài khoản",
    "bankAccountName": "Tên chủ tài khoản",
    "isDefault": "Địa chỉ mặc định",
    "isPrimary": "Ảnh / cửa hàng chính",
    "reason": "Lý do",
    "note": "Ghi chú",
    "notes": "Ghi chú",
    "itemName": "Tên hạng mục",
    "partName": "Tên linh kiện",
    "itemCode": "Mã hạng mục",
    "partCode": "Mã linh kiện",
    "minPrice": "Giá tối thiểu",
    "maxPrice": "Giá tối đa",
    "priceUnit": "Đơn vị tính giá",
    "dateOfBirth": "Ngày sinh",
    "experienceYears": "Kinh nghiệm (năm)",
    "introduction": "Giới thiệu",
    "serviceIds": "Dịch vụ chuyên môn",
    "imageUrl": "Đường dẫn ảnh",
    "caption": "Chú thích ảnh",
    "displayOrder": "Thứ tự",
    "file": "Tệp đính kèm",
    "data": "Thông tin",
    "total": "Tổng số",
    "totalPages": "Tổng số trang",
    "items": "Danh sách hạng mục",
    "details": "Các dòng báo giá",
    "distanceKm": "Khoảng cách (km)",
    "ratingAverage": "Điểm đánh giá trung bình",
    "quoteNumber": "Số báo giá",
    "itemType": "Loại hạng mục",
    "count": "Số lượng",
    "pendingByKind": "Hồ sơ theo loại",
    "members": "Thành viên",
    "specializations": "Chuyên môn",
    "user": "Tài khoản",
    "shop": "Cửa hàng",
    "technician": "Kỹ thuật viên",
    "profile": "Hồ sơ",
    "taxCode": "Mã số thuế",
    "gender": "Giới tính",
    "totalUsers": "Tài khoản",
    "totalPartners": "Đối tác",
    "totalManagers": "Quản lý",
    "totalShops": "Cửa hàng",
    "activeShops": "Cửa hàng hoạt động",
    "totalTechnicians": "Kỹ thuật viên",
    "verifiedTechnicians": "Kỹ thuật viên xác minh",
    "pendingRequests": "Hồ sơ chờ xét duyệt",
    "openComplaints": "Khiếu nại mở",
    "pendingCatalogProposals": "Đề xuất chờ duyệt",
    "ownerName": "Chủ sở hữu",
    "managers": "Quản lý cửa hàng",
    "applicantName": "Người nộp hồ sơ",
    "verifiedAt": "Ngày xác minh",
    "managerCount": "Số quản lý",
    "accountStatus": "Trạng thái tài khoản",
    "technicianStatus": "Trạng thái kỹ thuật viên",
    "lastLoginAt": "Đăng nhập gần nhất",
    "isCancelled": "Đã hủy",
    "newStatus": "Trạng thái sau",
    "oldStatus": "Trạng thái trước",
    "name": "Tên",
    "subject": "Tiêu đề",
    "issueDescription": "Tình trạng cần bảo hành",
    "state": "Trạng thái",
    "closedAt": "Kết thúc",
    "startDate": "Ngày bắt đầu",
    "endDate": "Hạn bảo hành",
    "warrantyCode": "Mã phiếu bảo hành",
    "terms": "Điều khoản",
    "warrantyDays": "Số ngày bảo hành",
    "warrantyTerms": "Điều khoản bảo hành",
    "isOpen": "Đang mở",
    "kind": "Loại hồ sơ",
    "code": "Mã danh mục",
    "unit": "Đơn vị",
    "suggestedPrice": "Giá đề xuất",
    "amount": "Thành tiền",
    "reference": "Mã đối soát",
    "confirmedAt": "Ngày xác nhận",
    "paidAt": "Ngày thanh toán",
    "invoiceNumber": "Số hóa đơn",
    "platformFee": "Phí nền tảng",
    "travelFee": "Phí di chuyển",
    "received": "Doanh thu thực nhận",
    "travelFees": "Tổng phí di chuyển",
    "platformFees": "Tổng phí nền tảng",
    "shopAmountAfterPlatformFee": "Shop nhận sau phí nền tảng",
    "paymentCount": "Số giao dịch",
    "payments": "Giao dịch thanh toán",
    "date": "Ngày",
    "startUtc": "Bắt đầu ca",
    "endUtc": "Kết thúc ca",
    "startTime": "Bắt đầu",
    "endTime": "Kết thúc",
    "versionNo": "Phiên bản",
    "validUntil": "Hiệu lực đến",
    "isSupplemental": "Báo giá bổ sung",
    "lastSeenAt": "Hoạt động gần nhất",
    "platform": "Nền tảng",
    "events": "Lịch sử sự kiện",
    "history": "Lịch sử",
    "covered": "Hạng mục được bảo hành",
    "requests": "Yêu cầu bảo hành",
    "snapshot": "Nội dung phiên bản",
    "settlement": "Thông tin đối soát",
    "complaint": "Khiếu nại",
    "proposal": "Đề xuất",
    "warranty": "Phiếu bảo hành",
    "request": "Yêu cầu",
    "shops": "Cửa hàng",
    "daily": "Theo ngày",
    "shifts": "Ca làm việc",
    "appointments": "Lịch hẹn",
    "isVerified": "Đã xác minh",
    "roleType": "Vai trò",
    "isPartner": "Đối tác",
    "managerName": "Chủ cửa hàng",
    "technicianName": "Kỹ thuật viên",
    "customerName": "Khách hàng",
    "method": "Phương thức",
    "path": "Đường dẫn",
    "statusCode": "Kết quả xử lý",
    "durationMs": "Thời gian xử lý (ms)",
    "action": "Thao tác",
    "statusHistory": "Lịch sử trạng thái",
    "scheduleHistory": "Lịch sử lịch hẹn",
    "priority": "Mức độ ưu tiên",
    "completedAt": "Ngày hoàn thành",
    "cancelledAt": "Ngày hủy",
    "cancelReason": "Lý do hủy",
    "assignedAt": "Thời điểm phân công",
    "acceptedAt": "Thời điểm tiếp nhận",
    "rejectedAt": "Thời điểm từ chối",
    "issuedAt": "Ngày phát hành",
    "expiresAt": "Thời hạn",
    "joinedAt": "Ngày tham gia",
    "leftAt": "Ngày rời cửa hàng",
    "respondedAt": "Ngày phản hồi",
    "sentAt": "Ngày gửi",
    "customerResponseAt": "Thời điểm khách phản hồi",
    "customerConfirmedAt": "Khách xác nhận lúc",
    "managerAcceptedAt": "Thời điểm nghiệm thu",
    "managerAccepted": "Đã nghiệm thu",
    "start": "Bắt đầu",
    "end": "Kết thúc",
    "fromDate": "Từ ngày",
    "toDate": "Đến ngày",
    "repairStatus": "Trạng thái sửa chữa",
    "assignmentStatus": "Trạng thái phân công",
    "scheduleStatus": "Trạng thái lịch",
    "paymentStatus": "Trạng thái thanh toán",
    "invoiceStatus": "Trạng thái hóa đơn",
    "quoteStatus": "Trạng thái báo giá",
    "shopStatus": "Trạng thái cửa hàng",
    "memberStatus": "Trạng thái thành viên",
    "invitationStatus": "Trạng thái lời mời",
    "userStatus": "Trạng thái tài khoản",
    "previousShopStatus": "Trạng thái cửa hàng trước đó",
    "shopRole": "Quyền tại cửa hàng",
    "currentUserRole": "Quyền của bạn",
    "role": "Vai trò",
    "accountType": "Loại tài khoản",
    "registrationType": "Loại tài khoản",
    "customerResponse": "Phản hồi của khách hàng",
    "originalRepairMethod": "Hình thức sửa chữa ban đầu",
    "reviewType": "Đối tượng đánh giá",
    "ownerType": "Loại chủ địa chỉ",
    "refType": "Loại thông báo",
    "purpose": "Mục đích",
    "source": "Nguồn gợi ý",
    "result": "Kết quả",
    "success": "Thành công",
    "isCustomerConfirmed": "Khách đã xác nhận",
    "isCurrent": "Đang hiện hành",
    "isLocked": "Đã khóa",
    "isDeleted": "Đã xóa",
    "isPaid": "Đã thanh toán",
    "isSettled": "Đã đối soát",
    "isVisible": "Đang hiển thị",
    "needInspection": "Cần khảo sát",
    "accept": "Đồng ý",
    "accepted": "Đồng ý",
    "inspectionCovered": "Thuộc phạm vi bảo hành",
    "inspectionNote": "Kết quả kiểm tra",
    "inspectedAt": "Thời điểm kiểm tra",
    "customerAccepted": "Khách đồng ý kết quả",
    "customerFeedback": "Phản hồi của khách",
    "customerRespondedAt": "Thời điểm khách phản hồi",
    "warrantyCount": "Số phiếu bảo hành",
    "repairReport": "Báo cáo sửa chữa",
    "survey": "Khảo sát",
    "report": "Báo cáo",
    "reports": "Báo cáo",
    "repairRequest": "Yêu cầu sửa chữa",
    "repairRequests": "Danh sách yêu cầu sửa chữa",
    "assignments": "Phân công kỹ thuật viên",
    "assignment": "Thông tin phân công",
    "schedules": "Lịch hẹn",
    "schedule": "Lịch hẹn",
    "warrantySchedules": "Lịch bảo hành",
    "quote": "Báo giá",
    "quotes": "Danh sách báo giá",
    "invoice": "Hóa đơn",
    "invoices": "Hóa đơn",
    "payment": "Thanh toán",
    "transactions": "Lịch sử giao dịch",
    "transaction": "Giao dịch",
    "review": "Đánh giá",
    "reviews": "Đánh giá",
    "reviewReply": "Phản hồi đánh giá",
    "reply": "Phản hồi",
    "replyContent": "Nội dung phản hồi",
    "comment": "Nhận xét",
    "averageRating": "Điểm đánh giá trung bình",
    "ratingCount": "Số lượt đánh giá",
    "reviewCount": "Số lượt đánh giá",
    "imageCount": "Số hình ảnh",
    "matchingShopCount": "Số cửa hàng phù hợp",
    "services": "Dịch vụ",
    "serviceNames": "Tên dịch vụ",
    "service": "Dịch vụ",
    "category": "Danh mục",
    "categories": "Danh mục",
    "repairItems": "Hạng mục sửa chữa",
    "repairParts": "Linh kiện",
    "repairItem": "Hạng mục sửa chữa",
    "repairPart": "Linh kiện",
    "parts": "Linh kiện",
    "partUsages": "Linh kiện đã sử dụng",
    "partUsage": "Linh kiện đã sử dụng",
    "priceHistory": "Lịch sử giá",
    "currentPrice": "Giá hiện hành",
    "prices": "Bảng giá",
    "defaultPrice": "Giá mặc định",
    "subtotal": "Tạm tính",
    "totalWithFees": "Tổng tiền gồm phụ phí",
    "snapshotTotalAmount": "Tổng tiền của phiên bản",
    "expectedTravelFee": "Phí di chuyển dự kiến",
    "expectedPlatformFee": "Phí nền tảng dự kiến",
    "expectedUpdatedAt": "Thời điểm cập nhật trước đó",
    "paidAmount": "Số tiền đã thanh toán",
    "remainingAmount": "Số tiền còn lại",
    "paymentReference": "Nội dung chuyển khoản",
    "bankTransactionCode": "Mã giao dịch ngân hàng",
    "transactionCode": "Mã giao dịch",
    "changeNote": "Nội dung thay đổi",
    "rejectionReason": "Lý do từ chối",
    "diagnosis": "Kết quả chẩn đoán",
    "recommendation": "Đề xuất sửa chữa",
    "workDescription": "Nội dung công việc",
    "shopEmail": "Email cửa hàng",
    "shopPhone": "Số điện thoại cửa hàng",
    "recipientEmail": "Email người nhận",
    "invitedByName": "Người gửi lời mời",
    "actorName": "Người thực hiện",
    "changedByName": "Người cập nhật",
    "senderName": "Người gửi",
    "address": "Địa chỉ",
    "addresses": "Địa chỉ đã lưu",
    "customer": "Khách hàng",
    "owner": "Chủ sở hữu",
    "recipient": "Người nhận",
    "applicant": "Người nộp hồ sơ",
    "manager": "Quản lý",
    "technicians": "Kỹ thuật viên",
    "invitations": "Lời mời",
    "images": "Hình ảnh",
    "imageUrls": "Hình ảnh",
    "attachments": "Tệp đính kèm",
    "fileName": "Tên tệp",
    "documentType": "Loại tài liệu",
    "documents": "Tài liệu",
    "fileType": "Định dạng tệp",
    "contentType": "Định dạng nội dung",
    "fileSize": "Dung lượng tệp",
    "sizeBytes": "Dung lượng tệp (byte)",
    "verification": "Hồ sơ xác minh",
    "verificationStatus": "Trạng thái xác minh",
    "latestRequest": "Hồ sơ gần nhất",
    "reviewNote": "Ghi chú xét duyệt",
    "oldState": "Trạng thái trước",
    "newState": "Trạng thái sau",
    "versions": "Các phiên bản",
    "snapshotJson": "Nội dung phiên bản",
    "messages": "Tin nhắn",
    "lastMessage": "Tin nhắn gần nhất",
    "conversation": "Hội thoại",
    "conversations": "Hội thoại",
    "lastReadAt": "Đọc gần nhất",
    "unreadCount": "Số chưa đọc",
    "notification": "Thông báo",
    "notifications": "Thông báo",
    "title": "Tiêu đề",
    "body": "Nội dung",
    "suggestions": "Dịch vụ gợi ý",
    "query": "Từ khóa",
    "useAi": "Sử dụng AI",
    "score": "Điểm phù hợp",
    "matchedKeywords": "Từ khóa phù hợp",
    "confidence": "Độ phù hợp",
    "revokedAt": "Thời điểm thu hồi phiên",
    "refreshExpiresAt": "Thời hạn phiên",
    "active": "Đang hoạt động",
    "httpMethod": "Phương thức yêu cầu",
    "entityType": "Loại đối tượng",
    "decision": "Quyết định",
    "ipAddress": "Địa chỉ IP",
    "userAgent": "Trình duyệt / thiết bị",
    "totalCount": "Tổng số",
    "pageNumber": "Trang",
    "results": "Kết quả",
    "summary": "Tổng quan",
    "hasMore": "Còn dữ liệu",
    "item": "Hạng mục",
    "repairItemRefId": "Hạng mục sửa chữa",
    "repairPartRefId": "Linh kiện",
    "serviceRefId": "Dịch vụ",
    "customerUserId": "Khách hàng",
    "includeHistory": "Bao gồm lịch sử",
    "sortBy": "Sắp xếp theo",
    "sort": "Sắp xếp",
    "sortOrder": "Thứ tự sắp xếp",
    "search": "Tìm kiếm",
    "limit": "Giới hạn",
    "customerVisible": "Khách hàng được xem",
    "previousStatus": "Trạng thái trước",
    "submittedAt": "Ngày nộp hồ sơ",
    "reviewedAt": "Ngày xét duyệt",
    "decisionAt": "Thời điểm quyết định",
    "effectiveFrom": "Hiệu lực từ ngày",
    "effectiveTo": "Hiệu lực đến ngày",
    "cancelledReason": "Lý do hủy",
    "replyAt": "Ngày phản hồi",
    "warrantyRequest": "Yêu cầu bảo hành",
    "warrantyRequests": "Yêu cầu bảo hành",
    "repairSchedule": "Lịch sửa chữa",
    "documentCount": "Số tài liệu",
    "reportType": "Loại báo cáo",
    "referenceCode": "Mã tham chiếu",
    "shopServices": "Dịch vụ cửa hàng",
    "totalRevenue": "Tổng doanh thu",
    "settledAt": "Ngày đối soát",
    "settled": "Đã đối soát",
    "settledAmount": "Số tiền đã đối soát",
    "isConfirmed": "Đã xác nhận",
    "isCompleted": "Đã hoàn thành",
    "submittedByName": "Người gửi",
    "reviewedByName": "Người xét duyệt",
    "snapshotReason": "Lý do lưu phiên bản",
    "registeredAt": "Ngày đăng ký",
    "hasActiveRequest": "Đang có yêu cầu",
    "validFrom": "Hiệu lực từ ngày",
    "isAvailable": "Có thể sử dụng",
    "isEligible": "Đủ điều kiện",
    "displayName": "Tên hiển thị",
    "totalReviews": "Tổng lượt đánh giá",
    "totalPrice": "Tổng giá",
    "actualAmount": "Số tiền thực tế",
    "beforeStatus": "Trạng thái trước",
    "afterStatus": "Trạng thái sau",
    "verificationState": "Trạng thái hồ sơ xác minh",
    "technicianShops": "Cửa hàng hợp tác",
    "roleName": "Vai trò",
    "customerPhone": "Điện thoại khách hàng",
    "contactName": "Người liên hệ",
    "contactPhone": "Điện thoại liên hệ",
    "servicePrice": "Giá dịch vụ",
    "repairItemName": "Tên hạng mục",
    "repairPartName": "Tên linh kiện",
    "invitedAt": "Ngày gửi lời mời",
    "validTo": "Hạn hiệu lực",
    "requestedAt": "Ngày gửi yêu cầu",
    "userName": "Tên tài khoản",
    "oldValue": "Giá trị trước",
    "newValue": "Giá trị sau",
    "fromStatus": "Trạng thái trước",
    "toStatus": "Trạng thái sau",
    "quoteVersion": "Phiên bản báo giá",
    "settledByName": "Người đối soát",
    "confirmedByName": "Người xác nhận",
    "customerEmail": "Email khách hàng",
    "platformFeeAmount": "Phí nền tảng",
    "travelFeeAmount": "Phí di chuyển",
    "requestKind": "Loại hồ sơ",
    "requestState": "Trạng thái hồ sơ"
};

    // Các mã được đối chiếu với Domain/Enums và các Service V13.
    const values = {
        repair: {1:'Chờ tiếp nhận',2:'Đã tiếp nhận',3:'Đã từ chối',4:'Đã phân công',5:'Đang khảo sát',6:'Đã báo giá',7:'Đã duyệt báo giá',8:'Đang sửa chữa',9:'Hoàn thành sửa chữa',10:'Đã thanh toán',11:'Đã hủy'},
        quote: {1:'Bản nháp',2:'Chờ phản hồi',3:'Đã chấp nhận',4:'Đã từ chối'},
        assignment: {1:'Chờ kỹ thuật viên nhận việc',2:'Đã nhận việc',3:'Đã từ chối',4:'Đã hủy'},
        schedule: {1:'Đã lên lịch',2:'Đã đổi lịch',3:'Đã hoàn thành',4:'Đã hủy'},
        warrantyRequest: {1:'Chờ tiếp nhận',2:'Đã phân công',3:'Đang kiểm tra / bảo hành',4:'Chờ nghiệm thu',5:'Đã nghiệm thu',6:'Đã từ chối',7:'Đã hủy'},
        warranty: {1:'Đã cấp'},
        invoice: {1:'Chưa thanh toán',2:'Đã thanh toán',3:'Đã hủy'},
        payment: {1:'Chờ xác nhận',2:'Thành công',3:'Thất bại'},
        user: {1:'Hoạt động',2:'Không hoạt động',3:'Tạm đình chỉ',4:'Bị cấm'},
        shop: {1:'Hoạt động',2:'Ngừng hoạt động',3:'Tạm đình chỉ',4:'Chờ xác minh',5:'Đang đóng cửa',6:'Đã đóng cửa'},
        member: {1:'Đang tham gia',2:'Không hoạt động',3:'Tạm đình chỉ'},
        technicianShop: {1:'Đang hợp tác',2:'Ngừng hợp tác'},
        technician: {1:'Hoạt động'},
        invitation: {1:'Chờ phản hồi',2:'Đã chấp nhận',3:'Đã từ chối',4:'Hết hạn',5:'Đã hủy'},
        partnerRequest: {1:'Bản nháp',2:'Chờ người nhận',3:'Chờ quản trị viên duyệt',4:'Cần bổ sung',5:'Hoàn tất',6:'Đã từ chối',7:'Đã hủy'},
        complaints: {1:'Mới mở',2:'Đang xử lý',3:'Đã giải quyết',4:'Đã từ chối'},
        proposals: {1:'Chờ duyệt',2:'Cần bổ sung',3:'Đã duyệt',4:'Đã từ chối',5:'Đã hủy'},
        review: {1:'Đang hiển thị'},
        conversation: {1:'Đang hoạt động'},
        ownerType: {1:'Khách hàng',2:'Cửa hàng'},
        role: {1:'Khách hàng',2:'Đối tác / Quản lý',3:'Kỹ thuật viên',4:'Quản trị viên'},
        shopRole: {1:'Chủ cửa hàng',2:'Quản lý cửa hàng',3:'Nhân viên'},
        registration: {1:'Khách hàng',2:'Đối tác',3:'Kỹ thuật viên'},
        gender: {0:'Nữ',1:'Nam'},
        repairMethod: {1:'Tại nhà',2:'Tại cửa hàng'},
        paymentMethod: {1:'Tiền mặt',3:'Chuyển khoản ngân hàng'},
        itemType: {1:'Dịch vụ',2:'Hạng mục sửa chữa',3:'Linh kiện'},
        partnerKind: {1:'Xác minh cửa hàng',2:'Xác minh kỹ thuật viên',3:'Chuyển nhượng cửa hàng',4:'Đóng cửa hàng',5:'Cập nhật chuyên môn'},
        reviewType: {1:'Cửa hàng',2:'Kỹ thuật viên'},
        customerResponse: {1:'Đã chấp nhận',2:'Đã từ chối'},
        purpose: {1:'Đăng ký tài khoản',2:'Đổi email',3:'Đổi mật khẩu',4:'Đổi số điện thoại'},
        // Source V13 chỉ xác nhận 2 là mức mặc định. Không tự suy đoán các mã khác.
        priority: {2:'Mặc định'},
        refType: {1:'Lời mời hợp tác',2:'Yêu cầu sửa chữa',3:'Phân công',4:'Lịch sửa chữa',5:'Báo giá',6:'Hóa đơn',7:'Thanh toán',8:'Đánh giá',9:'Phiếu bảo hành',10:'Yêu cầu bảo hành',11:'Cửa hàng',12:'Tin nhắn'}
    };

    const enumNames = {
        Pending:'Chờ xử lý', Accepted:'Đã chấp nhận', Rejected:'Đã từ chối', Cancelled:'Đã hủy',
        Active:'Hoạt động', Inactive:'Không hoạt động', Suspended:'Tạm đình chỉ', Banned:'Bị cấm',
        Owner:'Chủ cửa hàng', Manager:'Quản lý cửa hàng', Partner:'Đối tác', Staff:'Nhân viên',
        Customer:'Khách hàng', Technician:'Kỹ thuật viên', Admin:'Quản trị viên',
        Female:'Nữ', Male:'Nam', Draft:'Bản nháp', Sent:'Đã gửi', Expired:'Hết hạn',
        Offered:'Chờ nhận việc', Assigned:'Đã phân công', Inspecting:'Đang khảo sát', Quoted:'Đã báo giá',
        QuoteApproved:'Đã duyệt báo giá', Repairing:'Đang sửa chữa', Completed:'Hoàn thành', Paid:'Đã thanh toán',
        Scheduled:'Đã lên lịch', Rescheduled:'Đã đổi lịch', Closing:'Đang đóng cửa', Closed:'Đã đóng cửa',
        AwaitingRecipient:'Chờ người nhận', PendingAdmin:'Chờ quản trị viên duyệt', NeedsRevision:'Cần bổ sung',
        ShopVerification:'Xác minh cửa hàng', TechnicianVerification:'Xác minh kỹ thuật viên', TechnicianSpecialization:'Cập nhật chuyên môn', Transfer:'Chuyển nhượng cửa hàng', Closure:'Đóng cửa hàng',
        Open:'Chờ tiếp nhận', InProgress:'Đang xử lý', TechnicianCompleted:'Chờ nghiệm thu', Resolved:'Đã nghiệm thu',
        Service:'Dịch vụ', RepairItem:'Hạng mục sửa chữa', RepairPart:'Linh kiện',
        Register:'Đăng ký tài khoản', ChangeEmail:'Đổi email', ChangePassword:'Đổi mật khẩu', ChangePhone:'Đổi số điện thoại',
        Success:'Thành công', NotFound:'Không tìm thấy', InvalidStatus:'Trạng thái không phù hợp',
        InvalidInput:'Thông tin không hợp lệ', InvalidData:'Dữ liệu không hợp lệ', AlreadyExists:'Đã tồn tại',
        identity:'Giấy tờ định danh', business_license:'Giấy phép kinh doanh', shop_photo:'Ảnh cửa hàng',
        qualification:'Chứng chỉ chuyên môn', experience:'Minh chứng kinh nghiệm', transfer_agreement:'Thỏa thuận bàn giao', authorization:'Ủy quyền', other:'Khác',
        approve:'Chấp thuận', revise:'Yêu cầu bổ sung', reject:'Từ chối', rules:'Theo quy tắc', rule:'Theo quy tắc', ai:'AI',
        android:'Android', ios:'iOS', web:'Trình duyệt web', Android:'Android', iOS:'iOS', Web:'Trình duyệt web',
        GET:'Tra cứu', POST:'Tạo mới / gửi yêu cầu', PUT:'Cập nhật', PATCH:'Cập nhật', DELETE:'Xóa / hủy'
    };
    const explicit = { repairStatus:'repair', assignmentStatus:'assignment', scheduleStatus:'schedule', paymentStatus:'payment', invoiceStatus:'invoice', quoteStatus:'quote', accountStatus:'user', userStatus:'user', shopStatus:'shop', previousShopStatus:'shop', requestState:'partnerRequest', verificationState:'partnerRequest', requestKind:'partnerKind', memberStatus:'member', technicianStatus:'technician', invitationStatus:'invitation', roleType:'role', role:'role', shopRole:'shopRole', currentUserRole:'shopRole', registrationType:'registration', gender:'gender', repairMethod:'repairMethod', originalRepairMethod:'repairMethod', paymentMethod:'paymentMethod', itemType:'itemType', reviewType:'reviewType', ownerType:'ownerType', customerResponse:'customerResponse', purpose:'purpose', priority:'priority', refType:'refType' };
    const containers = { statusHistory:'repair', scheduleHistory:'schedule', schedules:'schedule', schedule:'schedule', appointments:'schedule', assignments:'assignment', assignment:'assignment', quote:'quote', quotes:'quote', versions:'quote', snapshot:'quote', invoice:'invoice', invoices:'invoice', payment:'payment', payments:'payment', transactions:'payment', transaction:'payment', user:'user', users:'user', shop:'shop', shops:'shop', members:'member', invitations:'invitation', technician:'technician', warranty:'warranty', covered:'warranty', complaint:'complaints', proposal:'proposals' };
    const keyName = key => String(key || '').replace(/^./, c => c.toLowerCase());
    const own = (object, key) => Object.prototype.hasOwnProperty.call(object || {}, key);
    const has = (row, key) => own(row, key) || own(row, key[0].toUpperCase() + key.slice(1));
    const read = (row, key) => row?.[key] ?? row?.[key[0].toUpperCase() + key.slice(1)];
    const label = key => own(labels, keyName(key)) ? labels[keyName(key)] : null;

    function operationContext(operation = '') {
        const op = String(operation);
        if (/warranty-requests|WarrantyRequests|WarrantyRequest/i.test(op)) return 'warrantyRequest';
        if (/warranties|WarrantyPolicies|^policies$/i.test(op)) return 'warranty';
        if (/complaints/i.test(op)) return 'complaints';
        if (/proposals/i.test(op)) return 'proposals';
        if (/quote/i.test(op)) return 'quote';
        if (/Payment/i.test(op)) return 'payment';
        if (/Invoice|Billing/i.test(op)) return 'invoice';
        if (/Invitation/i.test(op)) return 'invitation';
        if (/Assignment/i.test(op)) return 'assignment';
        if (/Schedule|^shifts$/i.test(op)) return 'schedule';
        if (/Shop\.(GetMembers|GetMemberDetail|UpdateMember|RemoveMember)/i.test(op)) return 'member';
        if (/Shop\.(GetTechnicians|GetTechnicianDetail)|Technician\.GetMyShops|Manager\.(AddTechnicianToShop|UpdateTechnicianShop|GetTechnicians|GetTechnicianDetail)/i.test(op)) return 'technicianShop';
        if (/admin-users|^users$/i.test(op)) return 'user';
        if (/admin-shops|^shops$|Shop\.(GetMyShops|GetProfile)/i.test(op)) return 'shop';
        if (/admin-technicians|Technician\.GetProfile/i.test(op)) return 'technician';
        if (/Workflow|admin-requests/i.test(op)) return 'partnerRequest';
        if (/Review/i.test(op)) return 'review';
        if (/Messaging|Conversation/i.test(op)) return 'conversation';
        if (/Repair|Manager.*Request/i.test(op)) return 'repair';
        return '';
    }

    // Ngữ cảnh được xác định theo từng bản ghi và tên nhóm, không dùng một bảng trạng thái chung.
    function contextFor(row, inherited = '', group = '') {
        const groupKey = keyName(group);
        const context = groupKey === 'statusHistory' && inherited ? inherited : (containers[groupKey] || inherited);
        if (!row || typeof row !== 'object' || Array.isArray(row)) return context;
        if (has(row,'warrantyScheduleId')) return 'schedule';
        if (has(row,'warrantyRequestId') && !has(row,'warrantyScheduleId')) return 'warrantyRequest';
        if (has(row,'partnerRequestId')) return 'partnerRequest';
        if (has(row,'complaintId')) return 'complaints';
        if (has(row,'catalogProposalId') || has(row,'proposalId')) return 'proposals';
        if (has(row,'paymentId') || has(row,'paymentTransactionId') || (has(row,'paymentMethod') && !has(row,'invoiceNumber'))) return 'payment';
        if (has(row,'invoiceId') && (has(row,'invoiceNumber') || has(row,'issuedAt') || context === 'invoice')) return 'invoice';
        if (has(row,'repairScheduleId') || has(row,'scheduleId')) return 'schedule';
        if (has(row,'repairAssignmentId') || has(row,'assignmentId')) return 'assignment';
        if (has(row,'invitationId')) return 'invitation';
        if (has(row,'shopMemberId') || has(row,'shopRole') && has(row,'managerId')) return 'member';
        if (has(row,'technicianShopId')) return 'technicianShop';
        if (has(row,'quoteId') && (has(row,'quoteNumber') || has(row,'isSupplemental') || context === 'quote')) return 'quote';
        if (has(row,'warrantyId') && !has(row,'warrantyRequestId')) return 'warranty';
        if (has(row,'reviewId')) return 'review';
        if (has(row,'repairRequestId') && (has(row,'priority') || has(row,'preferredDate') || has(row,'repairMethod') || context === 'repair')) return 'repair';
        if (has(row,'roleType') && !has(row,'shopRole')) return 'user';
        if (has(row,'conversationId') && !has(row,'messageId')) return 'conversation';
        return context;
    }

    function domainFor(key, context) {
        const k = keyName(key);
        if (explicit[k]) return explicit[k];
        if (/^(status|oldStatus|newStatus|beforeStatus|afterStatus|fromStatus|toStatus|state|oldState|newState)$/i.test(k)) return context;
        if (k === 'warrantyStatus') return 'warrantyRequest';
        if (k === 'customerAccepted') return '';
        if (k === 'kind') return ['proposals','warranty'].includes(context) ? 'itemType' : context === 'partnerRequest' ? 'partnerKind' : '';
        return '';
    }

    function enumValue(key, value, context = '', row = {}) {
        const k = keyName(key), domain = domainFor(k, context);
        if (value == null || value === '') return 'Chưa có thông tin';
        if (domain === 'role' && Number(value) === 2 && has(row,'isPartner')) return read(row,'isPartner') ? 'Đối tác / Chủ cửa hàng' : 'Quản lý cửa hàng';
        if (domain === 'gender' && typeof value === 'boolean') return value ? 'Nam' : 'Nữ';
        if (domain === 'schedule' && k === 'status' && [1,2].includes(Number(value)) && (has(row,'customerConfirmedAt') || has(row,'isCustomerConfirmed'))) {
            if (!read(row,'customerConfirmedAt') && read(row,'isCustomerConfirmed') !== true) return 'Chờ khách xác nhận';
        }
        if (domain === 'repair' && value === 'Accepted') return values.repair[2];
        if (domain === 'repair' && value === 'Pending') return values.repair[1];
        if (domain === 'quote' && value === 'Sent') return values.quote[2];
        return values[domain]?.[value] || (own(enumNames, value) ? enumNames[value] : null) || (typeof value === 'string' && /[À-ỹđĐ]/.test(value) ? value : 'Chưa xác định');
    }

    const timestamp = new Intl.DateTimeFormat('en-GB', {timeZone:'Asia/Ho_Chi_Minh',day:'2-digit',month:'2-digit',year:'numeric',hour:'2-digit',minute:'2-digit',hourCycle:'h23'});
    function dateTime(value) {
        if (!value) return 'Chưa có thông tin';
        if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return value.split('-').reverse().join('/');
        const raw = String(value);
        const date = new Date(/Z$|[+-]\d{2}:?\d{2}$/i.test(raw) ? raw : raw + 'Z');
        if (Number.isNaN(date.getTime())) return 'Chưa có thông tin';
        const parts = Object.fromEntries(timestamp.formatToParts(date).map(p => [p.type,p.value]));
        return `${parts.day}/${parts.month}/${parts.year} ${parts.hour}:${parts.minute}`;
    }
    const moneyKey = /price(?!Unit)|amount|fee|^received$|^shopAmountAfterPlatformFee$|^subtotal$|^totalWithFees$|^revenue$/i;
    const codedKey = /(?:status|state|priority|kind|role|type|method|purpose|decision|source|customerResponse|statusName|stateName|roleName)$/i;
    const enumTextKeys = /^(accountType|documentType|decision|source|method|httpMethod|action|result|platform|entityType)$/i;

    function format(key, value, context = '', row = {}) {
        const k = keyName(key);
        if (value == null || value === '') return 'Chưa có thông tin';
        if (k === 'action' && typeof value === 'string' && value.startsWith('catalog:')) {
            const [, kind, action] = value.split(':');
            const subject = {categories:'nhóm dịch vụ', services:'dịch vụ', items:'hạng mục sửa chữa', parts:'linh kiện'}[kind];
            const verb = {create:'Tạo', update:'Cập nhật'}[action];
            return verb && subject ? `${verb} ${subject}` : 'Cập nhật danh mục';
        }
        if (k === 'action' && typeof value === 'string' && value.startsWith('request:')) return enumNames[value.split(':')[1]] || 'Xét duyệt hồ sơ';
        if (k === 'statusCode') return Number(value) >= 200 && Number(value) < 300 ? 'Thành công' : ({400:'Dữ liệu không hợp lệ',401:'Chưa xác thực',403:'Không có quyền',404:'Không tìm thấy',409:'Xung đột dữ liệu',429:'Quá nhiều yêu cầu',500:'Lỗi hệ thống'}[value] || 'Không thành công');
        if (/^(statusName|stateName|roleName)$/.test(k)) return enumValue(k.replace(/Name$/, ''), value, context, row);
        if (domainFor(k,context) || (codedKey.test(k) && !enumTextKeys.test(k) && typeof value !== 'boolean')) return enumValue(k,value,context,row);
        if (enumTextKeys.test(k)) return (own(enumNames, value) ? enumNames[value] : null) || (/^(?:[A-Za-z_]+|[A-Za-z]+[A-Z][A-Za-z]*|\d+)$/.test(String(value)) ? 'Chưa xác định' : String(value));
        if (typeof value === 'boolean') return value ? 'Có' : 'Không';
        if (moneyKey.test(k) && typeof value === 'string' && /^-?\d+(?:\.\d+)?$/.test(value)) value = Number(value);
        if (typeof value === 'number' && moneyKey.test(k)) return value.toLocaleString('vi-VN') + ' đ';
        if (typeof value === 'number') return value.toLocaleString('vi-VN');
        if (typeof value === 'string' && /^\d{4}-\d{2}-\d{2}(?:T|$)/.test(value)) return dateTime(value);
        if (typeof value === 'string' && /^\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?$/.test(value) && /time|from|to|hour|start|end/i.test(k)) return value.slice(0,5);
        return String(value);
    }

    function choices(key, context = '') {
        return Object.entries(values[domainFor(key,context)] || {}).map(([value,text]) => [Number(value),text]);
    }

    // Không hiển thị khóa nội bộ, bí mật, metadata kỹ thuật hay trường chưa có nhãn được duyệt.
    const hidden = key => /(?:Id|Ids)$/.test(key) || /(?:_id|_ids)$/i.test(key) || /^(id|ids)$/i.test(key) || /password|token|hash|binary|registrationData|snapshotJson|securityStamp|fingerprint|(?:url|urls)$|^latitude$|^longitude$|^path$|^queryString$|^userAgent$|^ipAddress$/i.test(key);

    // Chỉ dùng cho thông báo/lịch sử hệ thống; không sửa nội dung tin nhắn của người dùng.
    function systemText(value) {
        const text = String(value || '');
        if (text === 'Created') return 'Tạo báo giá ban đầu';
        if (text === 'Baseline before first V7 edit') return 'Lưu phiên bản trước lần chỉnh sửa đầu tiên';
        if (text === 'Sent to customer') return 'Gửi báo giá cho khách hàng';
        return text.replace(/\s*#\d+\b/g,'').replace(/Phân công:\s*(?:chưa có|\d+)\s*→\s*\d+\.?\s*/gi,'Cập nhật phân công. ')
            .replace(/\b(Manager|Customer|Technician|Admin|Partner|Owner)\b/g, match => enumNames[match])
            .replace(/\b(ShopVerification|TechnicianVerification|TechnicianSpecialization|AwaitingRecipient|PendingAdmin|NeedsRevision|Completed|Rejected|Cancelled|Transfer|Closure|Draft)\b/g, match => enumNames[match]);
    }

    window.FixNearDisplay = Object.freeze({label, contextFor, operationContext, domainFor, enumValue, format, choices, hidden, dateTime, systemText});
})();
