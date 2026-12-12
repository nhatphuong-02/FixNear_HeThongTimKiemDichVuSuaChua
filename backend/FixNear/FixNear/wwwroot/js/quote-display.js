(() => {
    'use strict';

    const display = window.FixNearDisplay;
    const read = (obj, key) => obj?.[key] ?? obj?.[key[0].toUpperCase() + key.slice(1)];
    const typeOf = row => Number(read(row, 'itemType'));
    const catalogId = row => read(row, 'catalogId') ?? read(row, ({1: 'serviceRefId', 2: 'repairItemRefId', 3: 'repairPartRefId'})[typeOf(row)] || 'catalogId');
    const itemType = row => ({1: 'Dịch vụ', 2: 'Hạng mục sửa chữa', 3: 'Linh kiện'})[typeOf(row)] || 'Hạng mục chưa xác định';
    const money = value => value == null ? 'Chưa có thông tin' : Number(value).toLocaleString('vi-VN', {maximumFractionDigits: 2}) + ' đ';
    const quantity = value => value == null ? '—' : Number(value).toLocaleString('vi-VN', {maximumFractionDigits: 2});
    const status = value => display.enumValue('status', value, 'quote');
    const text = value => String(value ?? '').trim();
    const nameOrMissing = 'Tên hạng mục không được lưu';

    function matchLine(row, presentation) {
        const id = read(row, 'quoteDetailId');
        const ref = catalogId(row);
        return (presentation?.lines || []).find(line =>
            (id != null && Number(read(line, 'quoteDetailId')) === Number(id)) ||
            (ref != null && typeOf(line) === typeOf(row) && Number(catalogId(line)) === Number(ref)));
    }

    // Bản nháp chưa chốt bảo hành. Phiên bản đã lưu không bao giờ bị thay đổi bởi cấu hình hiện tại.
    function lineDisplay(row, presentation, isDraft, historical) {
        const current = matchLine(row, presentation);
        const savedName = text(read(row, 'name'));
        const name = historical ? (savedName || text(current?.name) || nameOrMissing)
            : (text(current?.name) || savedName || nameOrMissing);
        const source = historical ? row : (current || row);
        const days = read(source, 'warrantyDays');
        const terms = text(read(source, 'warrantyTerms'));
        const policy = (d, t) => ({
            label: d == null ? 'Chưa cấu hình chính sách' : Number(d) > 0 ? `${d} ngày` : 'Không áp dụng bảo hành',
            terms: Number(d) > 0 ? text(t) : '',
            covered: Number(d) > 0
        });
        let warranty;
        let preview = null;
        if (historical && isDraft) {
            warranty = Number(days) > 0 ? {...policy(days, terms), label: `${days} ngày (chưa chốt)`}
                : {label: 'Chưa chốt tại phiên bản nháp', terms: '', covered: false};
            // Chỉ dự kiến cho dòng còn tồn tại trong báo giá đang nháp, không gán cho lịch sử cũ.
            if (presentation?.isDraft && current) preview = policy(current.warrantyDays, current.warrantyTerms);
        } else if (isDraft && !current) {
            warranty = {label: 'Chưa tải được chính sách', terms: '', covered: false};
        } else if (historical && days == null) {
            warranty = {label: 'Phiên bản không lưu dữ liệu bảo hành', terms: '', covered: false};
        } else {
            warranty = policy(days, terms);
        }
        return {name, nameFromCurrent: historical && !savedName && !!current?.name,
            type: itemType(row), description: text(read(row, 'description')),
            quantity: read(row, 'quantity'), unitPrice: read(row, 'unitPrice'), amount: read(row, 'amount'), warranty, preview};
    }

    function totals(quote) {
        const subtotal = read(quote, 'totalAmount');
        const travel = read(quote, 'travelFee');
        const platform = read(quote, 'platformFee');
        const complete = [subtotal, travel, platform].every(v => v != null && Number.isFinite(Number(v)));
        return {subtotal, travel, platform, total: complete ? Math.round((Number(subtotal) + Number(travel) + Number(platform)) * 100) / 100 : null};
    }

    function el(tag, value, cls) {
        const node = document.createElement(tag);
        if (value != null) node.textContent = value;
        if (cls) node.className = cls;
        return node;
    }
    function section(parent, title) {
        const card = el('section', null, 'fixnear-card');
        card.append(el('h3', title, 'h5 mb-3'));
        parent.append(card);
        return card;
    }
    function facts(parent, pairs) {
        const dl = el('dl', null, 'v8-data mb-0');
        for (const [key, value] of pairs) dl.append(el('dt', key), el('dd', value));
        parent.append(dl);
    }
    function policyCell(cell, warranty, prefix = '') {
        cell.append(el('strong', prefix + warranty.label, warranty.covered ? 'text-success' : 'text-muted'));
        if (warranty.terms) cell.append(el('div', warranty.terms, 'small mt-1'));
    }
    function render(parent, quote, presentation, {historical = false, version = null} = {}) {
        const draft = Number(read(quote, 'status')) === 1;
        const details = read(quote, 'details') || [];
        const summary = section(parent, historical ? 'Thông tin phiên bản' : 'Thông tin báo giá');
        const pairs = [ ['Số báo giá', read(quote, 'quoteNumber') || 'Chưa có thông tin'],
            ['Trạng thái', status(read(quote, 'status'))], ['Loại báo giá', read(quote, 'isSupplemental') ? 'Báo giá bổ sung' : 'Báo giá ban đầu'],
            ['Hiệu lực đến', read(quote, 'validUntil') ? display.dateTime(read(quote, 'validUntil')) : 'Không giới hạn'] ];
        if (version) {
            pairs.push(['Ngày lưu phiên bản', display.dateTime(version.createdAt)]);
            if (version.reason) pairs.push(['Nội dung thay đổi', display.systemText(version.reason)]);
        }
        facts(summary, pairs);
        const card = section(parent, 'Các hạng mục báo giá');
        if (historical && draft) card.append(el('p', 'Phiên bản nháp chưa chốt bảo hành. Chính sách hiện hành (nếu có) chỉ để tham khảo, không phải cam kết của phiên bản này.', 'small text-fixnear-brown'));
        else if (draft) card.append(el('p', 'Bảo hành dự kiến theo chính sách cửa hàng; được chốt khi gửi báo giá.', 'small text-fixnear-brown'));
        const wrap = el('div', null, 'table-responsive');
        const table = el('table', null, 'table records-table align-middle quote-lines-table');
        const thead = el('thead'), head = el('tr');
        for (const title of ['Hạng mục', 'Số lượng', 'Đơn giá', 'Thành tiền', historical && draft ? 'Bảo hành tại phiên bản' : draft ? 'Bảo hành dự kiến' : 'Bảo hành đã chốt']) head.append(el('th', title));
        thead.append(head); table.append(thead);
        const tbody = el('tbody');
        for (const row of details) {
            const line = lineDisplay(row, presentation, draft, historical);
            const tr = el('tr'), item = el('td');
            item.append(el('small', line.type, 'd-block text-fixnear-brown'), el('strong', line.name));
            if (line.nameFromCurrent) item.append(el('div', 'Tên theo danh mục hiện tại', 'small text-muted'));
            if (line.description) item.append(el('div', line.description, 'small mt-1'));
            const warranty = el('td', null, 'quote-warranty-cell');
            policyCell(warranty, line.warranty);
            if (line.preview) {
                const preview = el('div', null, 'quote-current-policy mt-2');
                preview.append(el('small', 'Chính sách hiện hành (tham khảo)', 'd-block text-fixnear-brown'));
                policyCell(preview, line.preview);
                warranty.append(preview);
            }
            tr.append(item, el('td', quantity(line.quantity), 'text-nowrap'), el('td', money(line.unitPrice), 'text-nowrap'), el('td', money(line.amount), 'text-nowrap fw-bold'), warranty);
            tbody.append(tr);
        }
        if (!details.length) {
            const row = el('tr'), cell = el('td', 'Chưa có hạng mục báo giá.', 'text-center');
            cell.colSpan = 5; row.append(cell); tbody.append(row);
        }
        table.append(tbody); wrap.append(table); card.append(wrap);
        const totalCard = section(parent, 'Tổng hợp chi phí'), t = totals(quote);
        facts(totalCard, [['Tiền sửa chữa', money(t.subtotal)], ['Phí di chuyển', money(t.travel)], ['Phí nền tảng', money(t.platform)]]);
        totalCard.append(el('h3', 'Tổng thanh toán: ' + money(t.total), 'detail-total h4 text-end mt-3 mb-0'));
        if (!historical && Array.isArray(read(quote, 'history')) && read(quote, 'history').length) {
            const history = section(parent, 'Lịch sử báo giá');
            for (const event of read(quote, 'history')) {
                const box = el('div', null, 'v8-record mb-2');
                box.append(el('strong', status(event.newStatus)), el('div', display.dateTime(event.createdAt), 'small text-fixnear-brown'));
                if (event.changeNote) box.append(el('div', display.systemText(event.changeNote), 'small'));
                history.append(box);
            }
        }
    }
    function toLocalInput(value) {
        if (!value) return '';
        const raw = String(value);
        const date = new Date(/Z$|[+-]\d{2}:?\d{2}$/i.test(raw) ? raw : raw + 'Z');
        return Number.isNaN(date.getTime()) ? '' : new Date(date.getTime() + 7 * 3600000).toISOString().slice(0, 16);
    }
    function toUtc(local) {
        return local ? new Date(local + '+07:00').toISOString() : null;
    }
    window.FixNearQuoteDisplay = Object.freeze({lineDisplay, totals, render, status, money, toLocalInput, toUtc});
})();
