(() => {
    'use strict';
    const detail = document.getElementById('ledgerDetail');
    if (detail) {
        const token = detail.querySelector('[name="__RequestVerificationToken"]').value;
        const root = detail.dataset.root;
        const status = document.getElementById('ledgerStatus');
        async function request(path, method = 'GET', body) { const headers = { 'X-FixNear-CSRF': token }; const opts = { method, headers, cache: 'no-store' }; if (body !== undefined) {
            headers['Content-Type'] = 'application/json';
            opts.body = JSON.stringify(body);
        } const res = await fetch(root + path, opts); const data = await res.json().catch(() => ({})); if (!res.ok)
            throw Error(data.message || 'Không thể thực hiện thao tác. Kiểm tra quyền hoặc trạng thái hiện tại.'); return data; }
        function error(e) { if (!status) return; status.className = 'alert alert-danger'; status.textContent = e.message; }
        for (const form of detail.querySelectorAll('form[data-ledger-api]'))
            form.addEventListener('submit', async (e) => { e.preventDefault(); if (!await window.fixnearConfirm(form.dataset.confirm))
                return; const b = form.querySelector('button'); b.disabled = true; try {
                const body = Object.fromEntries(new FormData(form));
                await request(form.dataset.ledgerApi, form.dataset.method, Object.keys(body).length ? body : undefined);
                location.reload();
            }
            catch (err) {
                error(err);
                b.disabled = false;
            } });
        const transfer = detail.querySelector('[data-transfer]');
        if (transfer)
            transfer.onclick = async () => { transfer.disabled = true; try {
                const d = await request('api/invoices/' + encodeURIComponent(transfer.dataset.transfer) + '/bank-transfer');
                const box = document.getElementById('transferInfo');
                box.replaceChildren();
                for (const [label, value] of [['Chủ tài khoản', d.bankAccountName], ['Số tài khoản', d.bankAccountNo], ['Số tiền', Number(d.totalAmount).toLocaleString('vi-VN') + ' đ'], ['Nội dung chuyển khoản', d.paymentReference]]) {
                    const p = document.createElement('p');
                    p.textContent = label + ': ' + (value ?? '');
                    box.append(p);
                }
                const u = new URL(d.qrUrl);
                if (u.protocol === 'https:' && u.hostname === 'img.vietqr.io') {
                    const img = document.createElement('img');
                    img.src = u.href;
                    img.alt = 'Mã QR chuyển khoản';
                    img.className = 'img-fluid rounded';
                    img.referrerPolicy = 'no-referrer';
                    box.append(img);
                }
            }
            catch (err) {
                error(err);
            }
            finally {
                transfer.disabled = false;
            } };
    }
    const type = document.getElementById('reviewType');
    if (type) {
        const section = document.getElementById('reviewTechnician'), select = document.getElementById('technicianId');
        const change = () => { const on = type.value === '2'; section.hidden = !on; select.disabled = !on; select.required = on; };
        type.onchange = change;
        change();
    }
})();
// Xem trước và bỏ từng ảnh trước khi gửi multipart/form-data.
(() => {
    'use strict';
    const input = document.getElementById('reviewImages');
    const form = document.getElementById('reviewForm');
    const preview = document.getElementById('reviewImagePreview');
    const error = document.getElementById('reviewImageError');
    const count = document.getElementById('reviewImageCount');
    if (!input || !form || !preview || !error || !count)
        return;
    let urls = [];
    const allowedTypes = ['image/jpeg', 'image/png', 'image/webp'];
    const maxBytes = 3 * 1024 * 1024;
    function validate(files) {
        if (files.length > 10)
            return 'Chỉ được chọn tối đa 10 ảnh.';
        if (files.reduce((sum, file) => sum + file.size, 0) > 25 * 1024 * 1024)
            return 'Tổng dung lượng ảnh không được vượt quá 25 MiB.';
        if (files.some(file => file.size <= 0 || file.size > maxBytes ||
            (file.type && !allowedTypes.includes(file.type))))
            return 'Ảnh phải là JPEG, PNG hoặc WebP, tối đa 3 MiB mỗi ảnh.';
        return '';
    }
    function releasePreviews() {
        urls.forEach(url => URL.revokeObjectURL(url));
        urls = [];
    }
    function render() {
        releasePreviews();
        preview.replaceChildren();
        const files = Array.from(input.files || []);
        error.textContent = validate(files);
        count.textContent = files.length ? `Đã chọn ${files.length} ảnh` : 'Chưa chọn ảnh.';
        for (const [index, file] of files.entries()) {
            const card = document.createElement('div');
            card.className = 'review-preview-card';
            if (file.size <= maxBytes && allowedTypes.includes(file.type)) {
                const url = URL.createObjectURL(file);
                urls.push(url);
                const image = document.createElement('img');
                image.src = url;
                image.alt = `Ảnh đánh giá ${index + 1}`;
                image.className = 'rounded border';
                card.append(image);
            }
            const remove = document.createElement('button');
            remove.type = 'button';
            remove.className = 'btn btn-sm btn-outline-danger';
            remove.textContent = `Bỏ ảnh ${index + 1}`;
            remove.addEventListener('click', () => {
                if (typeof DataTransfer === 'undefined') {
                    input.value = '';
                }
                else {
                    const transfer = new DataTransfer();
                    Array.from(input.files).forEach((item, i) => {
                        if (i !== index)
                            transfer.items.add(item);
                    });
                    input.files = transfer.files;
                }
                render();
            });
            card.append(remove);
            preview.append(card);
        }
    }
    input.addEventListener('change', render);
    form.addEventListener('submit', event => {
        error.textContent = validate(Array.from(input.files || []));
        if (error.textContent)
            event.preventDefault();
    });
    window.addEventListener('pagehide', releasePreviews);
})();
