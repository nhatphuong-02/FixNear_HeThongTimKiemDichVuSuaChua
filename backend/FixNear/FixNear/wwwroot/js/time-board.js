(() => {
    'use strict';
    const dayMs = 86400000, hourMs = 3600000, offset = 7 * hourMs;
    function parse(value) {
        if (!value) return NaN;
        const raw = String(value);
        return Date.parse(/(?:Z|[+-]\d{2}:\d{2})$/i.test(raw) ? raw : raw + 'Z');
    }
    const dayStart = day => Date.parse(day + 'T00:00:00+07:00');
    const dayKey = millis => new Date(millis + offset).toISOString().slice(0, 10);
    const clock = millis => new Date(millis + offset).toISOString().slice(11, 16);
    const dayText = day => day.split('-').reverse().join('/');
    function node(tag, cls, text) {
        const e = document.createElement(tag);
        if (cls) e.className = cls;
        if (text != null) e.textContent = text;
        return e;
    }
    // Cắt các ca qua nửa đêm vào đúng ngày và xếp các khoảng giao nhau thành nhiều làn.
    function segments(events, day) {
        const start = dayStart(day), end = start + dayMs;
        const pieces = events.map(event => ({ ...event, rawStart: parse(event.start), rawEnd: parse(event.end) }))
            .filter(event => Number.isFinite(event.rawStart) && Number.isFinite(event.rawEnd) && event.rawStart < end && event.rawEnd > start && event.rawEnd > event.rawStart)
            .map(event => ({ ...event, left: Math.max(start, event.rawStart), right: Math.min(end, event.rawEnd) }))
            .sort((a, b) => a.left - b.left || a.right - b.right);
        const lanes = [];
        for (const event of pieces) {
            let lane = lanes.findIndex(value => value <= event.left);
            if (lane < 0) lane = lanes.length;
            lanes[lane] = event.right;
            event.lane = lane;
            event.leftPercent = (event.left - start) / dayMs * 100;
            event.widthPercent = (event.right - event.left) / dayMs * 100;
        }
        return { pieces, lanes: Math.max(1, lanes.length) };
    }
    function render(host, day, people, events, onSelect) {
        const wrap = node('div', 'mb-4');
        wrap.append(node('h3', 'h6 fw-bold mb-2', dayText(day)));
        const scroll = node('div', 'fn-calendar-scroll');
        scroll.tabIndex = 0; scroll.setAttribute('aria-label', 'Bảng thời gian ngày ' + dayText(day));
        const table = node('div', 'fn-calendar');
        const heading = node('div', 'fn-calendar-row');
        const hours = node('div', 'fn-calendar-hours');
        for (let i = 0; i < 24; i++) hours.append(node('span', '', String(i).padStart(2, '0')));
        heading.append(node('div', 'fn-calendar-name fw-semibold', 'Kỹ thuật viên'), hours); table.append(heading);
        for (const person of people) {
            const line = node('div', 'fn-calendar-row');
            const track = node('div', 'fn-calendar-track');
            const data = segments(events.filter(event => event.person === person.id), day);
            track.style.minHeight = `${Math.max(52, data.lanes * 47 + 5)}px`;
            for (const event of data.pieces) {
                const label = `${clock(event.rawStart)}–${clock(event.rawEnd)} · ${event.title}`;
                const block = node('button', `fn-calendar-event ${event.tone || ''}`, label);
                block.type = 'button'; block.title = label + (event.status ? ' · ' + event.status : '');
                block.style.left = event.leftPercent + '%'; block.style.width = event.widthPercent + '%';
                block.style.top = (5 + event.lane * 47) + 'px';
                block.onclick = () => onSelect(event);
                track.append(block);
            }
            line.append(node('div', 'fn-calendar-name fw-medium', person.name), track); table.append(line);
        }
        if (!people.length) table.append(node('p', 'p-3 mb-0', 'Chưa có kỹ thuật viên hoặc lịch hẹn trong ngày.'));
        scroll.append(table); wrap.append(scroll); host.append(wrap);
    }
    window.FixNearTimeBoard = { parse, dayKey, dayStart, clock, dayText, segments, render, dayMs };
    const host = document.getElementById('repairTimeBoard');
    if (!host) return;
    const rows = JSON.parse(document.getElementById('repairTimeData').textContent);
    const events = rows.map((row, index) => ({
        person: row.technicianId || row.technicianName || 'unassigned', personName: row.technicianName || 'Chưa phân công', title: (row.isWarranty ? 'Bảo hành · ' : '') + (row.services?.join(', ') || 'Lịch hẹn sửa chữa'),
        start: row.startTime, end: row.endTime, status: row.statusName,
        tone: row.status === 3 ? 'done' : row.status === 4 || !row.isCurrent ? 'cancelled' : row.customerConfirmedAt && parse(row.startTime) > Date.now() ? 'future' : '',
        href: host.dataset.root + (row.isWarranty ? 'WarrantyWeb/RequestDetail/' + row.warrantyRequestId : 'Records/Detail/' + row.repairRequestId)
    }));
    const people = [...new Map(events.map(e => [e.person, { id: e.person, name: e.personName }])).values()];
    // Các ngày trong trang kết quả hiện tại. Dùng phân trang gốc để không bỏ qua dữ liệu.
    const days = new Set();
    for (const event of events) {
        const first = Math.max(parse(event.start), dayStart(host.dataset.from));
        const last = Math.min(parse(event.end), dayStart(host.dataset.to) + dayMs);
        if (!Number.isFinite(first) || !Number.isFinite(last) || first >= last) continue;
        for (let cursor = dayStart(dayKey(first)); cursor < last; cursor += dayMs) days.add(dayKey(cursor));
    }
    const list = document.getElementById('repairScheduleCards');
    const boardButton = document.getElementById('repairBoardMode');
    const listButton = document.getElementById('repairListMode');
    function setMode(board) {
        host.hidden = !board; list.hidden = board;
        boardButton.className = 'btn ' + (board ? 'btn-fixnear' : 'btn-outline-fixnear');
        listButton.className = 'btn ' + (board ? 'btn-outline-fixnear' : 'btn-fixnear');
    }
    if (days.size) for (const day of [...days].sort()) render(host, day, people, events, event => { location.href = event.href; });
    else host.append(node('p', 'py-4 text-center', 'Không có lịch trong khoảng ngày này.'));
    boardButton.onclick = () => setMode(true); listButton.onclick = () => setMode(false);
    setMode(host.dataset.role !== '1');
})();
