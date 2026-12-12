(() => {
    'use strict';
    const app = document.getElementById('shopCatalog');
    if (!app?.dataset.shop) return;
    const $ = id => document.getElementById(id);
    const root = app.dataset.root;
    const shop = app.dataset.shop;
    const token = app.querySelector('[name="__RequestVerificationToken"]').value;
    const shopBase = `api/shops/${shop}/`;
    const serviceBase = `api/manager/shops/${shop}/services`;
    const priceBase = 'api/manager/service-prices';
    const configs = {
        services: { title: 'Dịch vụ cửa hàng', id: 'shopServiceId', name: 'serviceName', endpoint: serviceBase },
        prices: { title: 'Bảng giá dịch vụ', id: 'servicePriceId', name: 'serviceName', endpoint: priceBase },
        items: { title: 'Hạng mục sửa chữa', id: 'shopRepairItemId', name: 'itemName', endpoint: shopBase + 'repair-items', catalogId: 'repairItemId', nested: 'shopItem', defaultPrice: 'defaultPrice' },
        parts: { title: 'Linh kiện', id: 'shopRepairPartId', name: 'partName', endpoint: shopBase + 'repair-parts', catalogId: 'repairPartId', nested: 'shopPart', defaultPrice: 'currentPrice' }
    };
    const tabs = app.dataset.kind === 'services' ? ['services', 'prices'] : ['items', 'parts'];
    const params = new URLSearchParams(location.search);
    let tab = tabs.includes(params.get('tab')) ? params.get('tab') : tabs[0];
    let page = 1, totalPages = 1, generation = 0, busy = false, editing = null;
    const size = 15;
    const node = (tag, text, cls) => {
        const element = document.createElement(tag);
        if (text != null) element.textContent = text;
        if (cls) element.className = cls;
        return element;
    };
    function status(id, message, error = false) {
        $(id).className = message ? 'alert alert-' + (error ? 'danger' : 'success') : '';
        $(id).textContent = message || '';
    }
    async function api(path, method = 'GET', body) {
        const response = await fetch(root + path, { method, cache: 'no-store', headers: { 'Content-Type': 'application/json', 'X-FixNear-CSRF': token }, ...(body === undefined ? {} : { body: JSON.stringify(body) }) });
        const data = await response.json().catch(() => ({}));
        if (!response.ok) throw Error(data.message || 'Không thể thực hiện. Kiểm tra quyền và dữ liệu.');
        return data;
    }
    const money = value => value == null ? 'Chưa có giá' : Number(value).toLocaleString('vi-VN') + ' đ';
    const normalize = value => String(value || '').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd');
    function listUrl(config, pageNumber = page) {
        if (tab === 'services') return config.endpoint;
        if (tab === 'prices') return config.endpoint + '?' + new URLSearchParams({ shopId: shop, includeHistory: true });
        const query = new URLSearchParams({ page: pageNumber, pageSize: size });
        if ($('catalogSearch').value.trim()) query.set('keyword', $('catalogSearch').value.trim());
        if ($('catalogState').value) query.set('isActive', $('catalogState').value);
        return config.endpoint + '?' + query;
    }
    function action(text, callback, cls = 'btn-secondary-fixnear') {
        const button = node('button', text, 'btn btn-sm ' + cls);
        button.type = 'button';
        button.onclick = callback;
        return button;
    }
    function renderTabs() {
        $('catalogTabs').replaceChildren(...tabs.map(key => action(configs[key].title, () => {
            if (busy) return;
            tab = key;
            page = 1;
            $('catalogSearch').value = '';
            $('catalogState').value = '';
            renderTabs();
            load();
        }, key === tab ? 'btn-fixnear' : 'btn-secondary-fixnear')));
    }
    function renderRows(rows) {
        const config = configs[tab];
        $('catalogRows').replaceChildren();
        for (const row of rows) {
            const tr = node('tr');
            const info = tab === 'services' ? (row.categoryName || 'Chưa có danh mục') : money(row.price) + (row.unit || row.priceUnit ? ' / ' + (row.unit || row.priceUnit) : '');
            const stateCell = node('td');
            stateCell.append(node('span', row.isActive ? 'Đang hoạt động' : 'Ngừng hoạt động', 'fn-record-tag ' + (row.isActive ? 'done' : '')));
            const controls = node('td');
            const group = node('div', '', 'd-flex flex-wrap gap-2');
            group.append(action('Chi tiết / cập nhật', () => openEditor(row)));
            if (tab === 'services') group.append(action(row.isActive ? 'Ngừng dịch vụ' : 'Kích hoạt', async () => {
                if (busy || !await window.fixnearConfirm((row.isActive ? 'Ngừng' : 'Kích hoạt') + ' dịch vụ này?')) return;
                busy = true;
                try { await api(config.endpoint + '/' + row[config.id] + '/' + (row.isActive ? 'deactivate' : 'activate'), 'PATCH'); await load('Đã cập nhật trạng thái.'); }
                catch (error) { status('catalogStatus', error.message, true); }
                finally { busy = false; }
            }));
            controls.append(group);
            tr.append(node('td', row[config.name] || 'Chưa có tên', 'fw-semibold'), node('td', info), stateCell, controls);
            $('catalogRows').append(tr);
        }
        if (!rows.length) {
            const tr = node('tr'), td = node('td', 'Không có bản ghi phù hợp.', 'text-center py-4');
            td.colSpan = 4; tr.append(td); $('catalogRows').append(tr);
        }
    }
    async function load(message = '') {
        const ticket = ++generation, config = configs[tab];
        $('catalogRows').replaceChildren();
        status('catalogStatus', 'Đang tải dữ liệu…');
        try {
            const data = await api(listUrl(config));
            if (ticket !== generation) return;
            let rows = data.data || [];
            if (tab === 'services' || tab === 'prices') {
                const term = normalize($('catalogSearch').value);
                const filter = $('catalogState').value;
                rows = rows.filter(row => normalize(row[config.name]).includes(term) && (!filter || String(row.isActive) === filter));
                totalPages = Math.max(1, Math.ceil(rows.length / size));
                page = Math.min(page, totalPages);
                rows = rows.slice((page - 1) * size, page * size);
            } else totalPages = Math.max(1, data.totalPages || 1);
            renderRows(rows);
            $('catalogPage').textContent = `Trang ${page} / ${totalPages}`;
            $('catalogPrev').disabled = page <= 1;
            $('catalogNext').disabled = page >= totalPages;
            status('catalogStatus', message);
        } catch (error) { if (ticket === generation) status('catalogStatus', error.message, true); }
    }
    function field(name, label, type, value = '', options = null, required = false) {
        const wrapper = node('div', '', type === 'textarea' ? 'col-12' : 'col-md-6');
        const caption = node('label', label, 'form-label');
        caption.htmlFor = 'catalog-' + name;
        const input = node(options ? 'select' : type === 'textarea' ? 'textarea' : 'input', '', options ? 'form-select' : 'form-control');
        input.id = caption.htmlFor; input.name = name; input.required = required;
        if (options) for (const [id, text] of options) input.add(new Option(text, id));
        else if (type === 'textarea') { input.rows = 4; input.maxLength = 1000; }
        else { input.type = type; if (type === 'number') { input.min = '0'; input.step = '0.01'; } }
        input.value = value ?? '';
        wrapper.append(caption, input); $('catalogFields').append(wrapper);
        return input;
    }
    async function choices(config) {
        if (tab === 'services') {
            const [catalog, existing] = await Promise.all([api('api/manager/services'), api(serviceBase)]);
            const added = new Set((existing.data || []).map(row => row.serviceId));
            return (catalog.data || []).filter(row => !added.has(row.serviceId)).map(row => [row.serviceId, row.serviceName]);
        }
        if (tab === 'prices') return ((await api(serviceBase)).data || []).filter(row => row.isActive).map(row => [row.shopServiceId, row.serviceName]);
        // Danh mục hệ thống hỗ trợ phân trang; chỉ lấy mục chưa có trong cửa hàng.
        const rows = [];
        for (let i = 1; ; i++) {
            const data = await api(config.endpoint + '/catalog?' + new URLSearchParams({ page: i, pageSize: 50, added: false }));
            rows.push(...(data.data || []));
            if (i >= (data.totalPages || 1)) break;
        }
        return rows.map(row => [row[config.catalogId], row[config.name]]);
    }
    async function openEditor(row = null) {
        if (busy) return;
        const config = configs[tab];
        busy = true;
        editing = row;
        $('catalogList').hidden = true;
        $('catalogEditor').hidden = false;
        $('catalogFields').replaceChildren();
        $('catalogEditorTitle').textContent = row ? 'Chi tiết · ' + row[config.name] : 'Thêm ' + config.title.toLowerCase();
        $('catalogSave').disabled = true;
        status('catalogEditStatus', 'Đang tải…');
        window.fixnearBreadcrumbDetail?.(row ? 'Chi tiết' : 'Thêm mới', location.href, closeEditor);
        try {
            if (!row) {
                const options = await choices(config);
                if (!options.length) { status('catalogEditStatus', 'Không còn mục phù hợp để thêm.', true); return; }
                field(tab === 'services' ? 'serviceId' : tab === 'prices' ? 'shopServiceId' : config.catalogId, 'Chọn ' + config.title.toLowerCase(), 'select', '', [['', 'Chọn từ danh sách'], ...options], true);
            }
            if (tab === 'services') field('description', 'Mô tả tại cửa hàng', 'textarea', row?.description);
            else {
                const price = field('price', 'Đơn giá (đồng)', 'number', row?.price, null, true);
                if (tab === 'prices') {
                    price.min = '0.01';
                    field('minPrice', 'Giá tối thiểu (tùy chọn)', 'number', row?.minPrice);
                    field('maxPrice', 'Giá tối đa (tùy chọn)', 'number', row?.maxPrice);
                    const unit = field('priceUnit', 'Đơn vị tính', 'text', row?.priceUnit); unit.maxLength = 50;
                } else if (row) field('isActive', 'Trạng thái', 'select', String(row.isActive), [['true', 'Đang hoạt động'], ['false', 'Ngừng hoạt động']], true);
            }
            if (tab === 'prices' && row && !row.isActive) { status('catalogEditStatus', 'Đây là phiên bản giá cũ. Không thể sửa giá đã hết hiệu lực.', true); return; }
            status('catalogEditStatus', '');
            $('catalogSave').disabled = false;
        } catch (error) { status('catalogEditStatus', error.message, true); }
        finally { busy = false; }
    }
    function closeEditor() {
        if (busy) return;
        $('catalogEditor').hidden = true;
        $('catalogList').hidden = false;
        editing = null;
        window.fixnearBreadcrumbReset?.();
    }
    $('catalogEditForm').onsubmit = async event => {
        event.preventDefault();
        if (busy) return;
        busy = true; $('catalogSave').disabled = true;
        try {
            const body = Object.fromEntries(new FormData(event.target));
            for (const key of ['serviceId', 'shopServiceId', 'repairItemId', 'repairPartId', 'price', 'minPrice', 'maxPrice']) {
                if (Object.hasOwn(body, key)) body[key] = body[key] === '' ? null : Number(body[key]);
            }
            if (Object.hasOwn(body, 'isActive')) body.isActive = body.isActive === 'true';
            const config = configs[tab];
            const endpoint = config.endpoint + (editing ? '/' + editing[config.id] : '') + (tab === 'prices' ? '?' + new URLSearchParams({ shopId: shop }) : '');
            if (!await window.fixnearConfirm('Lưu thay đổi cho cửa hàng này?')) return;
            await api(endpoint, editing ? 'PUT' : 'POST', body);
            busy = false; closeEditor(); await load('Đã lưu thay đổi.');
        } catch (error) { status('catalogEditStatus', error.message, true); }
        finally { busy = false; $('catalogSave').disabled = false; }
    };
    $('catalogSearchForm').onsubmit = event => { event.preventDefault(); page = 1; load(); };
    $('catalogAdd').onclick = () => openEditor();
    $('catalogCancel').onclick = closeEditor;
    $('catalogPrev').onclick = () => { if (page > 1) { page--; load(); } };
    $('catalogNext').onclick = () => { if (page < totalPages) { page++; load(); } };
    renderTabs(); load();
})();
