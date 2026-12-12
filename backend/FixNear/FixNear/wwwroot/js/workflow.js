(() => {
    'use strict';
    const app = document.getElementById('workflowPortal');
    if (!app)
        return;
    const role = Number(app.dataset.role), uid = Number(app.dataset.uid), root = app.dataset.root, token = app.querySelector('[name="__RequestVerificationToken"]').value;
    const $ = id => document.getElementById(id), base = 'api/partner-workflow/';
    let page = 1, selected = 0, total = 0, me = null;
    const section = app.dataset.section || 'history';
    const requestKind = app.dataset.kind;
    const showList = !['open', 'managers', 'operational'].includes(section);
    const formSections = {
        'Tạo cửa hàng mới': 'open', 'Sửa hồ sơ cửa hàng chưa duyệt': 'verification',
        'Tạo lại hồ sơ xác minh': 'verification', 'Tạo tài khoản quản lý': 'managers',
        'Bổ nhiệm lại quản lý cũ': 'managers', 'Hoàn tất tài khoản chờ kích hoạt': 'managers',
        'Yêu cầu chuyển nhượng': 'transfer', 'Yêu cầu đóng cửa hàng': 'closure',
        'Tạm ngừng / mở lại': 'operational'
    };
    const state = ['', 'Nháp', 'Chờ người nhận', 'Chờ quản trị viên', 'Cần bổ sung', 'Hoàn tất', 'Từ chối', 'Đã hủy'], kind = ['', 'Xác minh cửa hàng', 'Xác minh kỹ thuật viên', 'Chuyển nhượng', 'Đóng cửa hàng', 'Cập nhật chuyên môn'];
    function node(tag, text, cls) { const e = document.createElement(tag); if (text !== undefined)
        e.textContent = text; if (cls)
        e.className = cls; return e; }
    function msg(s, ok = false) { const el = $('workflowMessage'); el.textContent = s; el.className = 'alert ' + (ok ? 'alert-success' : 'alert-danger'); }
    async function request(path, method = 'GET', data) { const headers = { 'X-FixNear-CSRF': token }; if (data !== undefined && !(data instanceof FormData))
        headers['Content-Type'] = 'application/json'; const r = await fetch(root + path, { method, headers, body: data instanceof FormData ? data : data === undefined ? undefined : JSON.stringify(data) }); if (!r.ok) {
        const e = await r.json().catch(() => ({}));
        const errors = Object.values(e.errors || {}).flat();
        throw Error(e.message || errors[0] || (r.status === 429 ? 'Bạn thao tác quá nhanh. Vui lòng thử lại sau.' : 'Không thể thực hiện. Kiểm tra quyền hoặc trạng thái hồ sơ.'));
    } return r; }
    async function api(path, method = 'GET', data) { return (await request(base + path, method, data)).json(); }
    function action(label, fn, parent) { const b = node('button', label, 'btn btn-outline-secondary me-2 mb-2'); b.type = 'button'; b.onclick = async () => { if (!await window.fixnearConfirm('Xác nhận: ' + label + '?'))
        return; b.disabled = true; try {
        await fn();
        msg('Thao tác thành công.', true);
        if (selected) {
            location.assign(root + 'Workflow?' + new URLSearchParams({ section: showList ? section : 'history', recordId: selected }));
        }
        else
            await load();
    }
    catch (e) {
        msg(e.message);
    }
    finally {
        b.disabled = false;
    } }; parent.append(b); return b; }
    // Hộp thoại chỉ tồn tại trên trang Tài khoản quản lý của chủ cửa hàng.
    const activationDialog = $('managerActivationDialog');
    let activationTarget = null, activationBusy = false;
    function activationMessage(message, ok = false) {
        const el = $('managerActivationMessage');
        el.textContent = message;
        el.className = 'alert py-2 small ' + (ok ? 'alert-success' : 'alert-danger');
        el.hidden = !message;
    }
    function setActivationBusy(busy) {
        activationBusy = busy;
        for (const id of ['managerActivationSubmit', 'managerActivationResend', 'managerActivationCancel', 'managerActivationClose']) $(id).disabled = busy;
    }
    function activationPath(action) {
        return 'shops/' + activationTarget.shopId + '/managers/' + activationTarget.userId + '/owner-' + action;
    }
    function openActivation(shopId, userId, label, sent, recipientEmail) {
        if (!activationDialog || !Number(shopId) || !Number(userId)) throw Error('Không tìm thấy tài khoản cần kích hoạt.');
        activationTarget = { shopId: Number(shopId), userId: Number(userId) };
        $('managerActivationForm').reset();
        $('managerActivationConfirm').setCustomValidity('');
        $('managerActivationTarget').textContent = label || 'Tài khoản quản lý đang chờ kích hoạt';
        setActivationBusy(false);
        activationMessage(sent === true ? 'Máy chủ thư đã chấp nhận gửi tới email chủ cửa hàng. Nếu chưa nhận được, kiểm tra Tất cả thư, Thư rác và đúng địa chỉ bên trên.' : sent === false ? 'Tài khoản đã được tạo nhưng chưa gửi được email. Hãy gửi lại mã sau 60 giây.' : 'Nhập mã đã nhận. Nếu chưa có mã gửi cho chủ cửa hàng hoặc mã đã hết hạn, bấm Gửi lại mã.', sent !== false);
        if ($('managerActivationRecipient')) $('managerActivationRecipient').textContent = recipientEmail ? 'Email nhận mã: ' + recipientEmail : 'Mã gửi đến email của chủ cửa hàng.';
        activationDialog.showModal();
        $('managerActivationCode').focus();
    }
    if (activationDialog) {
        const activationForm = $('managerActivationForm');
        const close = () => { if (!activationBusy) activationDialog.close(); };
        $('managerActivationClose').onclick = close;
        $('managerActivationCancel').onclick = close;
        activationDialog.addEventListener('cancel', e => { if (activationBusy) e.preventDefault(); });
        activationDialog.addEventListener('close', () => {
            activationForm.reset();
            $('managerActivationConfirm').setCustomValidity('');
            activationMessage('');
            activationTarget = null;
            actions().catch(e => msg(e.message));
        });
        const validateMatch = () => $('managerActivationConfirm').setCustomValidity(
            $('managerActivationPassword').value === $('managerActivationConfirm').value ? '' : 'Mật khẩu xác nhận không khớp.');
        $('managerActivationPassword').oninput = validateMatch;
        $('managerActivationConfirm').oninput = validateMatch;
        $('managerActivationResend').onclick = async () => {
            if (!activationTarget || activationBusy) return;
            setActivationBusy(true);
            try {
                const r = await api(activationPath('resend'), 'POST');
                $('managerActivationCode').value = '';
                if ($('managerActivationRecipient') && (r.recipientEmail || r.recipientMasked)) $('managerActivationRecipient').textContent = 'Email nhận mã: ' + (r.recipientEmail || r.recipientMasked);
                activationMessage(r.emailSent ? 'Máy chủ thư đã chấp nhận gửi tới email chủ cửa hàng. Mã cũ không còn hiệu lực. Nếu chưa nhận được, kiểm tra Tất cả thư và Thư rác.' : 'Không gửi được email tới chủ cửa hàng. Kiểm tra email tài khoản, cấu hình SMTP và cửa sổ Output của máy chủ; thử lại sau 60 giây.', r.emailSent);
            } catch (e) { activationMessage(e.message); }
            finally { setActivationBusy(false); }
        };
        activationForm.onsubmit = async e => {
            e.preventDefault();
            if (!activationTarget || activationBusy) return;
            validateMatch();
            if (!activationForm.reportValidity()) return;
            setActivationBusy(true);
            try {
                const data = Object.fromEntries(new FormData(activationForm));
                await api(activationPath('activate'), 'POST', data);
                setActivationBusy(false);
                activationDialog.close();
                msg('Tài khoản quản lý đã được kích hoạt. Quản lý có thể đăng nhập bằng email và mật khẩu vừa được cấp.', true);
            } catch (e) { activationMessage(e.message); }
            finally { setActivationBusy(false); }
        };
    }
    function form(parent, label, fields, fn) {
        if (parent.id === 'wfForms' && formSections[label] !== section)
            return null;
        const d = node('details', undefined, 'border rounded p-3 mb-2');
        d.append(node('summary', label, 'fw-semibold'));
        const f = node('form', undefined, 'mt-3');
        for (const item of fields) {
            const [name, title, type = 'text', opts] = item;
            const lab = node('label', title, 'form-label');
            const input = type === 'select' ? node('select') : node('input');
            input.name = name;
            input.className = type === 'select' ? 'form-select mb-2' : 'form-control mb-2';
            if (type === 'select') {
                for (const v of opts || []) {
                    const opt = node('option', v[1]);
                    opt.value = v[0];
                    input.append(opt);
                }
            }
            else
                input.type = type;
            if (name === 'shopId' && type === 'select') {
                const preferred = new URLSearchParams(location.search).get('shopId');
                if (preferred && [...input.options].some(o => o.value === preferred)) input.value = preferred;
            }
            input.required = !title.endsWith('(tùy chọn)');
            if (type === 'select' && !(opts || []).length)
                input.add(new Option('Chọn thông tin', ''));
            if (type === 'file')
                input.accept = '.pdf,.png,.jpg,.jpeg';
            lab.append(input);
            lab.classList.add('d-block');
            f.append(lab);
        }
        const b = node('button', label, 'btn btn-fixnear');
        b.type = 'submit';
        f.append(b);
        f.onsubmit = async (e) => { e.preventDefault(); if (label !== 'Hoàn tất tài khoản chờ kích hoạt' && !await window.fixnearConfirm('Xác nhận: ' + label + '?'))
            return; b.disabled = true; try {
            const fd = new FormData(f);
            const result = await fn(fd);
            if (result === 'activation-open') { f.reset(); return; }
            msg('Thao tác thành công.', true);
            if (selected) {
                location.assign(root + 'Workflow?' + new URLSearchParams({ section: showList ? section : 'history', recordId: selected }));
            }
            else
                await load();
        }
        catch (err) {
            msg(err.message);
        }
        finally {
            b.disabled = false;
        } };
        d.append(f);
        parent.append(d);
        if (parent.id === 'wfForms')
            d.open = section !== 'managers' || label === 'Tạo tài khoản quản lý';
        const fill = (sel, rows, key, name) => { sel.replaceChildren(new Option('Chọn thông tin', '')); for (const r of rows)
            sel.add(new Option(r[name], r[key])); };
        const province = f.elements.provinceId, ward = f.elements.wardId;
        if (province && ward) {
            request('api/locations/provinces').then(r => r.json()).then(rows => fill(province, rows, 'provinceId', 'provinceName')).catch(e => msg(e.message));
            province.onchange = async () => { fill(ward, [], 'wardId', 'wardName'); if (province.value)
                try {
                    fill(ward, await (await request('api/locations/wards?provinceId=' + encodeURIComponent(province.value))).json(), 'wardId', 'wardName');
                }
                catch (e) {
                    msg(e.message);
                } };
        }
        const sh = f.elements.shopId, manager = f.elements.userId;
        if (sh && manager) {
            const update = async () => { try {
                const key = label === 'Bổ nhiệm lại quản lý cũ' ? 'formerManagerUserId' : label === 'Hoàn tất tài khoản chờ kích hoạt' ? 'pendingManagerUserId' : 'managerUserId';
                fill(manager, await (await request('Lookup?key=' + key + '&shopId=' + encodeURIComponent(sh.value))).json(), 'value', 'name');
                if (!manager.value && manager.options.length === 1) manager.options[0].text = 'Không có tài khoản phù hợp';
            }
            catch (e) {
                msg(e.message);
            } };
            sh.onchange = update;
            update();
        }
        return d;
    }
    const asObject = fd => Object.fromEntries([...fd.entries()].filter(([k, v]) => v !== ''));
    function toShop(fd) { const x = asObject(fd); x.provinceId = Number(x.provinceId); x.wardId = Number(x.wardId); return x; }
    const shopFields = [['shopName', 'Tên cửa hàng'], ['phone', 'Điện thoại', 'tel'], ['email', 'Email cửa hàng (tùy chọn)', 'email'], ['taxCode', 'Mã số thuế (tùy chọn)'], ['description', 'Mô tả (tùy chọn)'], ['provinceId', 'Tỉnh/thành', 'select', []], ['wardId', 'Phường/xã', 'select', []], ['addressLine', 'Địa chỉ'], ['recipientName', 'Người liên hệ'], ['recipientPhone', 'Điện thoại liên hệ', 'tel']];
    async function actions() {
        const box = $('wfForms');
        box.replaceChildren();
        $('wfActions').hidden = false;
        if (section === 'history') {
            $('wfActions').hidden = true;
            return;
        }
        if (role === 2) {
            me = await api('me');
            if (me.accountType !== 'Partner') {
                box.append(node('p', 'Tài khoản quản lý không được tạo hoặc nhận chuyển nhượng cửa hàng.'));
                return;
            }
            const owners = me.shops.filter(s => s.shopRole === 1), shops = owners.map(s => [String(s.shopId), s.shopName]);
            form(box, 'Tạo cửa hàng mới', shopFields, async (fd) => { const r = await api('shops', 'POST', toShop(fd)); selected = r.requestId; await actions(); });
            if (shops.length) {
                const sh = ['shopId', 'Cửa hàng', 'select', shops];
                form(box, 'Sửa hồ sơ cửa hàng chưa duyệt', [sh, ...shopFields], fd => api('shops/' + fd.get('shopId') + '/application', 'PUT', toShop(fd)));
                form(box, 'Tạo lại hồ sơ xác minh', [sh], async (fd) => { const r = await api('shops/' + fd.get('shopId') + '/verification', 'POST'); selected = r.partnerRequestId; });
                form(box, 'Tạo tài khoản quản lý', [sh, ['fullName', 'Họ và tên'], ['email', 'Email', 'email'], ['phone', 'Điện thoại (tùy chọn)', 'tel']], async fd => {
                    const shopId = fd.get('shopId');
                    const r = await api('shops/' + shopId + '/managers/owner-create', 'POST', asObject(fd));
                    openActivation(shopId, r.userId, fd.get('fullName') + ' · ' + fd.get('email'), r.emailSent, r.recipientEmail || r.recipientMasked);
                    return 'activation-open';
                });
                form(box, 'Bổ nhiệm lại quản lý cũ', [sh, ['userId', 'Quản lý cũ', 'select', []]], async fd => {
                    const shopId = fd.get('shopId'), userId = fd.get('userId');
                    const r = await api('shops/' + shopId + '/managers/' + userId + '/owner-restore', 'POST');
                    if (r.activationRequired) {
                        openActivation(shopId, userId, 'Quản lý vừa được bổ nhiệm lại', r.emailSent, r.recipientEmail || r.recipientMasked);
                        return 'activation-open';
                    }
                    await actions();
                });
                form(box, 'Hoàn tất tài khoản chờ kích hoạt', [sh, ['userId', 'Quản lý đang chờ kích hoạt', 'select', []]], async fd => {
                    openActivation(fd.get('shopId'), fd.get('userId'), 'Tài khoản quản lý đang chờ kích hoạt', null);
                    await $('managerActivationResend').onclick();
                    return 'activation-open';
                });
                form(box, 'Yêu cầu chuyển nhượng', [sh, ['recipientEmail', 'Email đối tác nhận', 'email'], ['reason', 'Lý do']], async (fd) => { const r = await api('shops/' + fd.get('shopId') + '/transfer', 'POST', asObject(fd)); selected = r.partnerRequestId; });
                form(box, 'Yêu cầu đóng cửa hàng', [sh, ['reason', 'Lý do']], async (fd) => { const r = await api('shops/' + fd.get('shopId') + '/closure', 'POST', asObject(fd)); selected = r.partnerRequestId; });
                form(box, 'Tạm ngừng / mở lại', [sh, ['active', 'Trạng thái', 'select', [['false', 'Tạm ngừng'], ['true', 'Mở lại']]]], fd => api('shops/' + fd.get('shopId') + '/operational', 'PUT', fd.get('active') === 'true'));
            }
        }
        else if (role === 3 && section === 'verification') {
            action('Tạo hồ sơ xác minh kỹ thuật viên', async () => { const r = await api('technician/verification', 'POST'); selected = r.partnerRequestId; }, box);
        }
        else if (role === 4) {
            $('wfActions').hidden = true;
        }
    }
    async function load() {
        $('wfListPanel').hidden = !showList;
        if (!showList) return;
        const query = new URLSearchParams({ page, state: $('wfState').value });
        if (role === 4) {
            query.set('pageSize', '30');
            const keyword = $('wfKeyword')?.value.trim();
            if (keyword) query.set('keyword', keyword);
        }
        if (requestKind) query.set('kind', requestKind);
        const data = role === 4
            ? await (await request('api/admin/requests?' + query)).json()
            : await api('requests?' + query);
        total = data.total;
        const list = $('wfList');
        list.replaceChildren();
        for (const r of data.items) {
            const tr = node('tr');
            const statusCell = node('td');
            const tone = r.state === 5 ? 'done' : [6, 7].includes(r.state) ? 'cancelled' : 'current';
            statusCell.append(node('span', state[r.state] || 'Chưa xác định', 'fn-record-tag ' + tone));
            const actionCell = node('td');
            const link = node('a', 'Xem chi tiết', 'btn btn-sm btn-fixnear');
            link.href = root + 'Workflow?' + new URLSearchParams({ section, recordId: r.partnerRequestId });
            actionCell.append(link);
            tr.append(node('td', kind[r.kind] || 'Chưa xác định'));
            if (role === 4) tr.append(node('td', r.applicantName || 'Chưa có thông tin'), node('td', r.shopName || 'Không áp dụng'));
            tr.append(statusCell, node('td', window.FixNearDisplay.dateTime(r.submittedAt || r.createdAt)), actionCell);
            list.append(tr);
        }
        if (!data.items.length) {
            const row = node('tr');
            const cell = node('td', 'Chưa có yêu cầu.', 'text-center py-4');
            cell.colSpan = role === 4 ? 6 : 4;
            row.append(cell);
            list.append(row);
        }
        $('wfPage').textContent = `Trang ${page}`;
        $('wfPrev').disabled = page <= 1;
        $('wfNext').disabled = page * 30 >= total;
    }
    async function detail(id) {
        selected = id;
        const d = await api('requests/' + id), r = d.request, box = $('wfDetailContent');
        $('wfDetail').hidden = false;
        box.replaceChildren();
        const listPanel = $('wfListPanel');
        listPanel.hidden = true;
        $('wfActions').hidden = true;
        window.fixnearBreadcrumbDetail?.('Chi tiết hồ sơ', root + 'Workflow?section=' + encodeURIComponent(section));
        box.append(node('h3', `${kind[r.kind] || 'Chưa xác định'} · ${state[r.state] || 'Chưa xác định'}`, 'h6'));
        if (d.shop)
            box.append(node('p', d.shop.shopName + ' · ' + d.shop.address));
        if (d.technician)
            box.append(node('p', d.technician.fullName + ' · ' + (d.technician.introduction || '')));
        if (d.applicant?.fullName)
            box.append(node('p', 'Người gửi: ' + d.applicant.fullName));
        if (r.reason)
            box.append(node('p', 'Lý do: ' + r.reason));
        if (r.reviewNote)
            box.append(node('p', 'Phản hồi: ' + window.FixNearDisplay.systemText(r.reviewNote)));
        if (d.specialization) {
            const proposal = node('section', undefined, 'border rounded-3 p-3 mb-3');
            proposal.append(node('h4', 'Nội dung đề nghị cập nhật chuyên môn', 'h5'));
            for (const [title, items] of [['Chuyên môn trước khi gửi', d.specialization.previous], ['Chuyên môn đề nghị', d.specialization.proposed]]) {
                proposal.append(node('h5', title, 'h6 mt-3'));
                const list = node('ul');
                for (const item of items || []) list.append(node('li', item.name));
                if (!list.children.length) list.append(node('li', 'Chưa có chuyên môn'));
                proposal.append(list);
            }
            proposal.append(node('p', 'Kinh nghiệm đề nghị: ' + (d.specialization.experienceYears ?? 'Chưa cập nhật')));
            proposal.append(node('p', 'Giới thiệu đề nghị: ' + (d.specialization.introduction || 'Chưa cập nhật')));
            box.append(proposal);
        }
        box.append(node('h4', 'Tài liệu và ảnh minh chứng', 'h6'));
        for (const file of d.documents) {
            const b = node('button', window.FixNearDisplay.format('documentType', file.documentType) + ' · ' + file.fileName, 'btn btn-outline-secondary me-2 mb-2');
            b.type = 'button';
            box.append(b);
            if (r.kind === 5 && ['image/png', 'image/jpeg'].includes(file.contentType)) {
                const preview = node('img', undefined, 'rounded border d-block mb-2');
                preview.alt = 'Ảnh minh chứng: ' + file.fileName;
                preview.style.cssText = 'max-width:240px;max-height:180px;object-fit:contain';
                box.append(preview);
                request(base + 'documents/' + file.partnerDocumentId).then(async response => {
                    const blob = await response.blob();
                    const url = URL.createObjectURL(new Blob([blob], {type: file.contentType}));
                    preview.onload = preview.onerror = () => URL.revokeObjectURL(url);
                    preview.src = url;
                }).catch(() => { preview.alt = 'Không tải được ảnh minh chứng'; });
            }
            b.onclick = async () => { try {
                const response = await request(base + 'documents/' + file.partnerDocumentId);
                const url = URL.createObjectURL(await response.blob());
                const a = node('a');
                a.href = url;
                a.download = file.fileName;
                a.click();
                setTimeout(() => URL.revokeObjectURL(url), 1000);
            }
            catch (e) {
                msg(e.message);
            } };
        }
        const submitter = r.submittedByUserId === uid, recipient = r.recipientUserId === uid;
        if (role === 2 && r.kind === 3 && r.state === 2 && !submitter) {
            action('Đồng ý nhận chuyển nhượng', () => api('requests/' + id + '/accept', 'POST'), box);
            action('Từ chối', () => api('requests/' + id + '/decline', 'POST'), box);
        }
        if (role !== 4 && (submitter || recipient) && [1, 2, 4].includes(r.state)) {
            form(box, 'Tải tài liệu', [['documentType', 'Loại giấy tờ', 'select', [['identity', 'Danh tính'], ['business_license', 'Đăng ký kinh doanh'], ['shop_photo', 'Ảnh cửa hàng'], ['qualification', 'Chứng chỉ'], ['experience', 'Minh chứng kinh nghiệm'], ['transfer_agreement', 'Thỏa thuận bàn giao'], ['authorization', 'Ủy quyền'], ['other', 'Khác']]], ['file', 'Tệp PDF/PNG/JPEG', 'file']], fd => api('requests/' + id + '/documents', 'POST', fd));
            if (submitter && [1, 4].includes(r.state))
                action('Gửi quản trị viên xét duyệt', () => api('requests/' + id + '/submit', 'POST'), box);
        }
        if (role !== 4 && (submitter || recipient) && r.isOpen)
            action('Hủy yêu cầu', () => api('requests/' + id + '/cancel', 'POST'), box);
        if (role === 4 && r.state === 3)
            form(box, 'Xét duyệt', [['decision', 'Kết quả', 'select', [['approve', 'Chấp thuận'], ['revise', 'Yêu cầu bổ sung'], ['reject', 'Từ chối']]], ['note', 'Ghi chú (tùy chọn)']], fd => api('requests/' + id + '/review', 'POST', asObject(fd)));
        box.append(node('h4', 'Lịch sử xử lý hồ sơ', 'h5 mt-4'));
        const progress = window.FixNearProgress;
        const events = (d.history || []).map(e => ({
            status: Number(e.state), label: state[e.state] || 'Chưa xác định',
            time: e.createdAt, note: window.FixNearDisplay.systemText(e.note || '')
        }));
        // Yêu cầu bổ sung là nhánh xử lý, không phải mốc bắt buộc của mọi hồ sơ.
        const path = Number(r.kind) === 3 ? [1, 2, 3, 5] : [1, 3, 5];
        const steps = progress.steps(events, Number(r.state), path, state, [5], [6, 7]);
        if (Number(r.state) === 4) steps.push({ label: 'Gửi lại hồ sơ xét duyệt', tone: 'future', note: 'Chưa thực hiện' }, { label: 'Hoàn tất xét duyệt', tone: 'future', note: 'Chưa thực hiện' });
        progress.render(box, steps, window.FixNearDisplay.dateTime);

    }
    $('wfReload').onclick = () => load().catch(e => msg(e.message));
    $('wfState').onchange = () => { page = 1; load().catch(e => msg(e.message)); };
    $('wfPrev').onclick = () => { if (page > 1) {
        page--;
        load().catch(e => msg(e.message));
    } };
    $('wfNext').onclick = () => { if (page * 30 < total) {
        page++;
        load().catch(e => msg(e.message));
    } };
    (async () => { const params = new URLSearchParams(location.search);
        if (role === 4 && params.get('state') === '3') $('wfState').value = '3';
        const id = Number(params.get('recordId')); if (id) {
        await detail(id);
    }
    else {
        await actions();
        await load();
    } })().catch(e => msg(e.message));
})();
