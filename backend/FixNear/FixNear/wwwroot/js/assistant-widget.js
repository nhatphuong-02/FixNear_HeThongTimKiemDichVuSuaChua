(() => {
    'use strict';

    const app = document.getElementById('fixnearAssistant');
    if (!app) return;

    const $ = id => document.getElementById(id);
    const root = app.dataset.root;
    const csrf = app.querySelector('[name="__RequestVerificationToken"]').value;
    const endpoint = 'api/chatbot/conversations';
    const role = Number(app.dataset.role);
    const roleLabel = app.dataset.roleLabel || 'khách hàng';
    const panel = $('assistantPanel');
    const toggle = $('assistantToggle');
    const messages = $('assistantMessages');
    const scroll = $('assistantScroll');
    const picker = $('assistantConversation');
    let currentId = null;
    let oldestId = null;
    let busy = false;
    let initialized = false;

    function node(tag, className, text) {
        const element = document.createElement(tag);
        if (className) element.className = className;
        if (text != null) element.textContent = text;
        return element;
    }

    async function api(path, method = 'GET', payload) {
        const response = await fetch(root + path, {
            method, credentials: 'same-origin', cache: 'no-store',
            headers: { 'X-FixNear-CSRF': csrf, 'Content-Type': 'application/json' },
            ...(payload === undefined ? {} : { body: JSON.stringify(payload) })
        });
        if (response.status === 204) return null;
        const data = await response.json().catch(() => null);
        if (!response.ok) {
            throw Error(response.status === 401 ? 'Phiên đăng nhập đã hết hạn.' :
                data?.message || 'Không thể thực hiện. Vui lòng thử lại.');
        }
        if (data === null) throw Error('Không nhận được dữ liệu hợp lệ.');
        return data;
    }

    function status(text = '') { $('assistantStatus').textContent = text; }

    function setBusy(value) {
        busy = value;
        for (const id of ['assistantSend', 'assistantNew', 'assistantOlder', 'assistantConversation', 'assistantInput', 'assistantRename', 'assistantDelete']) {
            $(id).disabled = value || (['assistantRename', 'assistantDelete'].includes(id) && !currentId);
        }
    }

    // Chỉ điều hướng đến các route MVC đã biết, không sử dụng URL tùy ý từ AI.
    function addLink(parent, path, label) {
        if (typeof path !== 'string' || !/^\/(Records|Ledger|WarrantyWeb|ScheduleWeb|ServiceWeb|ShopWeb|V8|Workflow|ShopSettings|MyShops|Work|Profile)(\/|\?|$)/i.test(path)) return;
        if (role === 4 && /^\/(ServiceWeb|ShopWeb)(\/|\?|$)/i.test(path)) return;
        const url = new URL(root + path.slice(1), location.origin);
        if (url.origin !== location.origin) return;
        const a = node('a', '', label);
        a.href = url.href;
        parent.append(a);
    }

    function resultCard(parent, title, detail) {
        const card = node('div', 'assistant-result');
        card.append(node('strong', '', title || 'Thông tin liên quan'));
        if (detail) card.append(node('div', 'small', detail));
        parent.append(card);
        return card;
    }

    function renderResult(parent, result) {
        if (!result) return;
        const source = { data: 'Tra cứu hồ sơ', ai: 'Gợi ý AI', gemini: 'Gợi ý AI', rules: 'Gợi ý theo quy tắc' }[result.source];
        if (source) parent.append(node('div', 'small fw-semibold mt-2', source));
        if (result.lookupAsOfUtc && window.FixNearDisplay) {
            parent.append(node('div', 'small', 'Dữ liệu tại: ' + window.FixNearDisplay.dateTime(result.lookupAsOfUtc)));
        }
        if (result.totalAmount != null) {
            parent.append(node('div', 'small fw-semibold', 'Tổng: ' + Number(result.totalAmount).toLocaleString('vi-VN') + ' đ'));
        }
        for (const record of result.records || []) {
            const detail = [record.shopName, record.statusLabel,
                record.amount == null ? '' : Number(record.amount).toLocaleString('vi-VN') + ' đ',
                record.count == null ? '' : 'Số lượng: ' + record.count].filter(Boolean).join(' · ');
            const title = window.FixNearDisplay ? window.FixNearDisplay.systemText(record.title) : String(record.title || '').replace(/\s*#\d+\b/g, '');
            const card = resultCard(parent, title, detail);
            if (record.startTime && window.FixNearDisplay) card.append(node('div', 'small', window.FixNearDisplay.dateTime(record.startTime))); 
            if (record.terms && record.warrantyDays != null) card.append(node('div', 'small', record.terms));
            addLink(card, record.webPath, 'Xem chi tiết');
        }
        if (result.listWebPath) addLink(parent, result.listWebPath, 'Xem danh sách hồ sơ');
        for (const service of result.suggestions || []) {
            const card = resultCard(parent, service.serviceName, service.categoryName);
            addLink(card, '/ServiceWeb/Detail/' + Number(service.serviceId), 'Xem dịch vụ');
        }
        for (const shop of result.nearbyShops || []) {
            const distance = Number(shop.distanceKm);
            const card = resultCard(parent, shop.shopName, [shop.address, Number.isFinite(distance) ? distance.toLocaleString('vi-VN', { maximumFractionDigits: 1 }) + ' km' : ''].filter(Boolean).join(' · '));
            addLink(card, '/ShopWeb/Detail/' + Number(shop.shopId), 'Xem cửa hàng');
        }
        if (result.nearbyMessage) parent.append(node('p', 'small mt-2', result.nearbyMessage));
    }

    function bubble(message) {
        const item = node('article', 'assistant-bubble' + (message.role === 1 ? ' user' : ''));
        const content = message.role === 2 && window.FixNearDisplay ? window.FixNearDisplay.systemText(message.content) : message.content;
        item.append(node('p', '', content));
        renderResult(item, message.result);
        return item;
    }

    function welcome() {
        messages.replaceChildren(node('article', 'assistant-bubble', role === 1
            ? 'Xin chào! Bạn có thể hỏi về dịch vụ sửa chữa, lịch hẹn, báo giá, hóa đơn hoặc bảo hành của mình.'
            : 'Xin chào! Trợ lý ' + roleLabel + ' hỗ trợ tra cứu theo quyền hiện tại. Chọn nội dung hỗ trợ để bắt đầu.'));
        oldestId = null;
        $('assistantOlder').hidden = true;
    }

    async function list() {
        const rows = [];
        for (let page = 1; page <= 3; page++) {
            const batch = await api(endpoint + '?page=' + page);
            rows.push(...batch);
            if (batch.length < 20) break;
        }
        picker.replaceChildren(new Option('Cuộc trò chuyện mới', ''));
        for (const row of rows) picker.add(new Option(row.title, row.aiConversationId));
        picker.value = currentId || '';
    }

    async function load(id) {
        if (!id) { welcome(); return; }
        messages.replaceChildren();
        oldestId = null;
        $('assistantOlder').hidden = true;
        const rows = await api(`${endpoint}/${id}/messages`);
        messages.replaceChildren(...rows.map(bubble));
        if (!rows.length) welcome();
        oldestId = rows[0]?.aiMessageId || null;
        $('assistantOlder').hidden = rows.length < 30;
        scroll.scrollTop = scroll.scrollHeight;
    }

    async function run(action) {
        if (busy) return;
        setBusy(true);
        status('');
        try { await action(); }
        catch (error) { status(error.message); }
        finally { setBusy(false); }
    }

    // Lấy danh sách shop theo quyền từ BE, không hiển thị ID nội bộ cho người dùng.
    async function loadShops() {
        if (role === 1) return;
        const keyword = $('assistantShopSearch').value.trim();
        const context = await api(endpoint + '/context?keyword=' + encodeURIComponent(keyword));
        const select = $('assistantShopId');
        const current = select.value;
        select.replaceChildren(new Option('Tất cả trong phạm vi quyền', ''));
        for (const shop of context.shops || []) select.add(new Option(shop.shopName, shop.shopId));
        if (Array.from(select.options).some(option => option.value === current)) select.value = current;
        if (context.hasMore) status('Có hơn 100 cửa hàng. Hãy tìm theo tên để thu hẹp danh sách.');
    }

    $('assistantShopSearchButton')?.addEventListener('click', () => run(loadShops));

    async function open() {
        panel.hidden = false;
        toggle.setAttribute('aria-expanded', 'true');
        if (!initialized) await run(async () => { welcome(); await list(); await loadShops(); initialized = true; });
        $('assistantInput').focus();
    }

    function close() { panel.hidden = true; toggle.setAttribute('aria-expanded', 'false'); toggle.focus(); }
    toggle.addEventListener('click', () => panel.hidden ? open() : close());
    $('assistantClose').addEventListener('click', close);
    panel.addEventListener('keydown', event => { if (event.key === 'Escape') close(); });
    $('assistantNearby').addEventListener('change', event => {
        $('assistantRadiusRow').hidden = !event.target.checked;
        $('assistantLookup').disabled = event.target.checked;
        if (event.target.checked) $('assistantLookup').value = 'none';
    });
    $('assistantLookup').addEventListener('change', () => {
        const period = $('assistantPeriod');
        if (period) period.hidden = !['revenue', 'availableTechnicians'].includes($('assistantLookup').value);
        if (role === 3 && $('assistantLookup').value !== 'none') $('assistantAi').checked = false;
    });
    picker.addEventListener('change', () => run(async () => {
        currentId = Number(picker.value) || null;
        $('assistantRenameForm').hidden = true;
        await load(currentId);
    }));
    $('assistantNew').addEventListener('click', () => run(async () => {
        currentId = null; picker.value = ''; $('assistantRenameForm').hidden = true; welcome();
    }));
    $('assistantOlder').addEventListener('click', () => run(async () => {
        if (!oldestId || !currentId) return;
        const height = scroll.scrollHeight;
        const rows = await api(`${endpoint}/${currentId}/messages?beforeId=${oldestId}`);
        messages.prepend(...rows.map(bubble));
        oldestId = rows[0]?.aiMessageId || oldestId;
        $('assistantOlder').hidden = rows.length < 30;
        scroll.scrollTop += scroll.scrollHeight - height;
    }));
    $('assistantRename').addEventListener('click', () => {
        $('assistantTitle').value = picker.selectedOptions[0]?.text || '';
        $('assistantRenameForm').hidden = false;
        $('assistantTitle').focus();
    });
    $('assistantCancelRename').addEventListener('click', () => { $('assistantRenameForm').hidden = true; });
    $('assistantRenameForm').addEventListener('submit', event => {
        event.preventDefault();
        run(async () => {
            if (!currentId) return;
            await api(`${endpoint}/${currentId}`, 'PATCH', { title: $('assistantTitle').value.trim() });
            $('assistantRenameForm').hidden = true;
            await list();
        });
    });
    $('assistantDelete').addEventListener('click', () => run(async () => {
        if (!currentId || !await window.fixnearConfirm('Bạn có muốn xóa cuộc trò chuyện này?')) return;
        await api(`${endpoint}/${currentId}`, 'DELETE');
        currentId = null; $('assistantRenameForm').hidden = true; welcome(); await list();
    }));

    function gps() {
        return new Promise((resolve, reject) => {
            if (!navigator.geolocation) { reject(Error('Thiết bị không hỗ trợ vị trí.')); return; }
            navigator.geolocation.getCurrentPosition(p => resolve(p.coords), () => reject(Error('Không thể lấy vị trí. Hãy cấp quyền vị trí hoặc bỏ chọn tìm gần bạn.')), { timeout: 10000 });
        });
    }

    $('assistantForm').addEventListener('submit', event => {
        event.preventDefault();
        const input = $('assistantInput');
        const message = input.value.trim();
        if (message.length < 2) return;
        run(async () => {
            const payload = { message, lookupType: $('assistantNearby').checked ? 'none' : $('assistantLookup').value, useAi: $('assistantAi').checked, findNearby: $('assistantNearby').checked };
            // Bộ lọc chỉ hỗ trợ tra cứu; BE tự kiểm tra quyền shop, không tin role từ giao diện.
            if (role !== 1) {
                const shopId = $('assistantShopId')?.value;
                if (shopId && !['none', 'activity'].includes(payload.lookupType)) payload.shopId = Number(shopId);
                if (['revenue', 'availableTechnicians'].includes(payload.lookupType)) {
                    const from = $('assistantFrom')?.value;
                    const to = $('assistantTo')?.value;
                    if (from) payload.from = new Date(from + ':00+07:00').toISOString();
                    if (to) payload.to = new Date(to + ':00+07:00').toISOString();
                }
                if (role !== 3 || payload.lookupType !== 'none') payload.useAi = false;
            }
            if (payload.findNearby) {
                const coords = await gps();
                Object.assign(payload, { latitude: coords.latitude, longitude: coords.longitude, radiusKm: Number($('assistantRadius').value) });
            }
            if (!currentId) {
                const created = await api(endpoint, 'POST', { title: message.slice(0, 80) });
                currentId = created.aiConversationId;
                messages.replaceChildren();
                await list();
            }
            status('Trợ lý đang xử lý…');
            const turn = await api(`${endpoint}/${currentId}/messages`, 'POST', payload);
            messages.append(bubble(turn.userMessage), bubble(turn.assistantMessage));
            oldestId ||= turn.userMessage.aiMessageId;
            input.value = '';
            scroll.scrollTop = scroll.scrollHeight;
            status('');
        });
    });
})();
