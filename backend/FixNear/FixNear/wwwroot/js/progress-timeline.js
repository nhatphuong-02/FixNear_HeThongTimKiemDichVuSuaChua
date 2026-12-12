(() => {
    'use strict';
    // Lịch sử có thật và các mốc dự kiến phải được phân biệt rõ.
    window.FixNearProgress = {
        steps(events, current, path, labels, terminal, stopped) {
            const sorted = [...events].sort((a, b) => String(a.time || '').localeCompare(String(b.time || '')));
            const result = sorted.map((item, i) => ({
                ...item,
                tone: stopped.includes(item.status) ? 'stopped' : i === sorted.length - 1 && item.status === current && !terminal.includes(current) ? 'current' : 'done'
            }));
            if (!result.length || result[result.length - 1].status !== current) {
                result.push({ status: current, label: labels[current] || 'Chưa xác định', note: 'Trạng thái hiện tại',
                    tone: stopped.includes(current) ? 'stopped' : terminal.includes(current) ? 'done' : 'current' });
            }
            if (!terminal.includes(current) && !stopped.includes(current)) {
                const index = path.indexOf(current);
                if (index >= 0) for (const status of path.slice(index + 1)) {
                    result.push({ status, label: labels[status], tone: 'future', note: 'Chưa thực hiện' });
                }
            }
            return result;
        },
        render(container, steps, formatTime) {
            const make = (tag, cls, value) => {
                const e = document.createElement(tag);
                if (cls) e.className = cls;
                if (value) e.textContent = value;
                return e;
            };
            const legend = make('div', 'progress-legend');
            for (const [tone, text] of [['done', 'Đã hoàn thành'], ['current', 'Hiện tại'], ['future', 'Sắp tới']]) {
                const span = make('span');
                span.append(make('i', 'progress-dot ' + tone), document.createTextNode(text));
                legend.append(span);
            }
            const list = make('ol', 'progress-timeline');
            for (const step of steps) {
                const li = make('li', 'progress-step ' + step.tone);
                const marker = make('span', 'progress-marker');
                marker.setAttribute('aria-hidden', 'true');
                marker.append(make('i', 'bi ' + ({ done: 'bi-check-lg', current: 'bi-clock', stopped: 'bi-x-lg', future: 'bi-circle' }[step.tone])));
                const body = make('div');
                body.append(make('strong', '', step.label));
                if (step.time) body.append(make('time', '', formatTime(step.time)));
                if (step.note) body.append(make('p', 'mb-0', step.note));
                li.append(marker, body);
                if (step.tone === 'current') li.append(make('span', 'progress-current-label', 'Hiện tại'));
                list.append(li);
            }
            container.append(legend, list);
        }
    };
})();
