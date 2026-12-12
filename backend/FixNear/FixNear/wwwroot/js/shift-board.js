(() => {
    'use strict';
    const app = document.getElementById('shiftBoard');
    if (!app || !document.getElementById('shiftFilters')) return;
    const $ = id => document.getElementById(id);
    const board = window.FixNearTimeBoard;
    const manager = app.dataset.role === '2';
    const root = app.dataset.root, token = app.querySelector('[name="__RequestVerificationToken"]').value;
    let busy = false, generation = 0, techs = [];
    const shop = () => $('shiftShop')?.value || '';
    const date = () => $('shiftDay').value;
    const days = () => Number($('shiftMode').value);
    function node(tag, text, cls) { const e = document.createElement(tag); e.textContent = text ?? ''; if (cls) e.className = cls; return e; }
    function status(id, text, error = false) { $(id).className = text ? 'alert alert-' + (error ? 'danger' : 'info') : ''; $(id).textContent = text; }
    async function api(path, method = 'GET', body) {
        const response = await fetch(root + path, { method, cache: 'no-store', headers: { 'X-FixNear-CSRF': token, 'Content-Type': 'application/json' }, ...(body === undefined ? {} : { body: JSON.stringify(body) }) });
        const data = await response.json().catch(() => ({}));
        if (!response.ok) throw Error(data.message || 'Không thể thực hiện. Kiểm tra thời gian, quyền và lịch trùng.');
        return data;
    }
    const fmt = value => window.FixNearDisplay.dateTime(value);
    async function load() {
        const ticket = ++generation;
        if (!date()) return;
        $('shiftDetail').hidden = true;
        if ($('shiftFormPanel')) $('shiftFormPanel').hidden = true;
        $('shiftCalendar').replaceChildren();
        status('shiftStatus', 'Đang tải lịch…');
        try {
            const start = board.dayStart(date()), end = start + days() * board.dayMs;
            const query = new URLSearchParams({ from: new Date(start).toISOString(), to: new Date(end).toISOString() });
            if (manager) query.set('shopId', shop());
            const result = await Promise.all([api('api/work-shifts?' + query), manager ? api('api/shops/' + encodeURIComponent(shop()) + '/technicians') : Promise.resolve({ data: [] })]);
            if (ticket !== generation) return;
            const data = result[0]; techs = result[1].data || [];
            const names = new Map(techs.map(t => [Number(t.technicianId), t.fullName || 'Kỹ thuật viên']));
            const events = [];
            for (const s of data.shifts || []) events.push({ person: Number(s.technicianId), start: s.startUtc, end: s.endUtc, title: 'Ca làm việc', status: 'Đã phân ca', tone: 'shift', type: 'shift', id: s.id, shopId: s.shopId });
            for (const s of data.appointments || []) events.push({ person: Number(s.technicianId), start: s.startTime, end: s.endTime, title: 'Lịch sửa chữa', status: s.status === 3 ? 'Đã hoàn thành' : s.isCustomerConfirmed ? 'Đã xác nhận' : 'Chờ khách xác nhận', tone: s.status === 3 ? 'done' : s.status === 4 ? 'cancelled' : s.isCustomerConfirmed && board.parse(s.startTime) > Date.now() ? 'future' : '', type: 'repair', id: s.repairRequestId });
            // Lịch bảo hành có phạm vi quyền giống lịch sửa chữa; không lấy lịch đã đóng.
            for (let page = 1; ; page++) {
                const q = new URLSearchParams(query);
                q.set('page', String(page)); q.set('pageSize', '100');
                const warranty = await api('api/warranty-schedules?' + q);
                if (ticket !== generation) return;
                const items = warranty.items || [];
                for (const item of items) events.push({ person: Number(item.technicianId), start: item.startTime, end: item.endTime, title: 'Lịch bảo hành', status: item.customerConfirmedAt ? 'Đã xác nhận' : 'Chờ khách xác nhận', tone: item.customerConfirmedAt && board.parse(item.startTime) > Date.now() ? 'future' : '', type: 'warranty', id: item.warrantyRequestId });
                if (!items.length || page * 100 >= Number(warranty.total || 0)) break;
            }
            // Lấy tên cả người chưa có lịch; nếu API chỉ có ID lịch cũ thì dùng nhãn trung tính, không lộ ID.
            for (const e of events) if (!names.has(e.person)) names.set(e.person, manager ? 'Kỹ thuật viên' : (app.dataset.personName || 'Lịch của tôi'));
            let people = [...names].map(([id, name]) => ({ id, name }));
            const requested = Number(app.dataset.selectedTech);
            if (manager && requested && names.has(requested)) people = people.filter(p => p.id === requested);
            if (!manager && !people.length) people = [{ id: null, name: 'Lịch của tôi' }];
            for (let cursor = start; cursor < end; cursor += board.dayMs) board.render($('shiftCalendar'), board.dayKey(cursor), people, events, e => detail(e, names.get(e.person)));
            if (manager) {
                $('shiftTech').replaceChildren(new Option('Chọn kỹ thuật viên', ''));
                for (const t of techs) $('shiftTech').add(new Option(t.fullName || 'Kỹ thuật viên', t.technicianId));
                if (techs.some(t => Number(t.technicianId) === requested)) $('shiftTech').value = String(requested);
            }
            status('shiftStatus', '');
        } catch (error) { if (ticket === generation) status('shiftStatus', error.message, true); }
    }
    function detail(event, name) {
        $('shiftDetail').hidden = false;
        $('shiftDetailTitle').textContent = event.title;
        $('shiftFacts').replaceChildren(); $('shiftActions').replaceChildren();
        for (const [label, value] of [['Kỹ thuật viên', name], ['Bắt đầu', fmt(event.start)], ['Kết thúc', fmt(event.end)], ['Trạng thái', event.status]]) $('shiftFacts').append(node('dt', label), node('dd', value));
        if (event.type === 'repair' || event.type === 'warranty') {
            const link = node('a', 'Chi tiết yêu cầu', 'btn btn-fixnear'); link.href = root + (event.type === 'warranty' ? 'WarrantyWeb/RequestDetail/' : 'Records/Detail/') + encodeURIComponent(event.id); $('shiftActions').append(link);
        } else if (manager && board.parse(event.start) > Date.now()) {
            const cancel = node('button', 'Hủy ca làm việc', 'btn btn-outline-danger'); cancel.type = 'button';
            cancel.onclick = async () => {
                if (busy) return; busy = true;
                try { if (!await window.fixnearConfirm('Bạn có muốn hủy ca làm việc này?')) return; await api('api/work-shifts/shops/' + encodeURIComponent(event.shopId) + '/' + event.id, 'DELETE'); await load(); status('shiftStatus', 'Đã hủy ca làm việc.'); }
                catch (error) { status('shiftStatus', error.message, true); } finally { busy = false; }
            }; $('shiftActions').append(cancel);
        }
        $('shiftDetail').scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    }
    function move(amount) { if (busy || !date()) return; $('shiftDay').value = board.dayKey(board.dayStart(date()) + amount * board.dayMs); load(); }
    $('shiftFilters').onsubmit = event => { event.preventDefault(); if (!busy) load(); };
    $('shiftShop')?.addEventListener('change', () => { app.dataset.selectedTech = ''; load(); });
    $('shiftPrev').onclick = () => move(-days()); $('shiftNext').onclick = () => move(days());
    $('shiftToday').onclick = () => { $('shiftDay').value = board.dayKey(Date.now()); load(); };
    if (manager) {
        $('shiftAdd').onclick = () => { $('shiftFormPanel').hidden = false; $('shiftStart').value = date() + 'T08:00'; $('shiftEnd').value = date() + 'T17:00'; $('shiftFormPanel').scrollIntoView({ behavior: 'smooth', block: 'nearest' }); };
        $('shiftCancel').onclick = () => { $('shiftFormPanel').hidden = true; };
        $('shiftForm').onsubmit = async event => {
            event.preventDefault(); if (busy) return; busy = true;
            const button = event.target.querySelector('button'); button.disabled = true;
            try {
                if (!await window.fixnearConfirm('Tạo ca làm việc theo thời gian đã chọn?')) return;
                await api('api/work-shifts/shops/' + encodeURIComponent(shop()), 'POST', { technicianId: Number($('shiftTech').value), start: $('shiftStart').value + ':00+07:00', end: $('shiftEnd').value + ':00+07:00' });
                await load(); status('shiftStatus', 'Đã tạo ca làm việc.');
            } catch (error) { status('shiftFormStatus', error.message, true); } finally { busy = false; button.disabled = false; }
        };
    }
    load();
})();
