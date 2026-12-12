(() => {
    'use strict';

    // Dùng chung dữ liệu danh mục cho mọi ô tìm kiếm tên dịch vụ.
    const cache = new Map();
    function getNames(url) {
        if (!cache.has(url)) {
            cache.set(url, fetch(url)
                .then(response => {
                    if (!response.ok) throw new Error('Không tải được danh mục');
                    return response.json();
                })
                .then(rows => Array.isArray(rows)
                    ? [...new Set(rows.map(row => row.serviceName).filter(name => typeof name === 'string'))]
                        .sort((a, b) => a.localeCompare(b, 'vi'))
                    : [])
                .catch(() => []));
        }
        return cache.get(url);
    }

    const normalize = value => value.toLocaleLowerCase('vi')
        .normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').trim();

    function attach(input, index) {
        const wrapper = document.createElement('div');
        wrapper.className = 'service-autocomplete';
        input.before(wrapper);
        wrapper.append(input);
        input.removeAttribute('list');
        input.autocomplete = 'off';
        input.setAttribute('role', 'combobox');
        input.setAttribute('aria-autocomplete', 'list');
        input.setAttribute('aria-expanded', 'false');

        const list = document.createElement('ul');
        list.id = `serviceSuggestions-${index}`;
        list.className = 'service-autocomplete-list';
        list.setAttribute('role', 'listbox');
        list.setAttribute('aria-label', 'Dịch vụ gợi ý');
        list.hidden = true;
        input.setAttribute('aria-controls', list.id);
        wrapper.append(list);

        let matches = [];
        let selected = -1;
        let revision = 0;

        function close() {
            revision++;
            list.hidden = true;
            input.setAttribute('aria-expanded', 'false');
            input.removeAttribute('aria-activedescendant');
            selected = -1;
        }

        function choose(name) {
            input.value = name;
            close();
            input.focus();
            close();
        }

        function highlight(index) {
            selected = index;
            for (const [i, option] of [...list.children].entries()) {
                option.setAttribute('aria-selected', String(i === selected));
            }
            const active = list.children[selected];
            if (active) {
                input.setAttribute('aria-activedescendant', active.id);
                active.scrollIntoView({ block: 'nearest' });
            }
        }

        async function render() {
            const current = ++revision;
            const query = normalize(input.value);
            if (!query) { close(); return; }
            const names = await getNames(input.dataset.serviceSearch);
            if (current !== revision || document.activeElement !== input) return;
            matches = names.filter(name => normalize(name).includes(query)).slice(0, 8);
            list.replaceChildren();
            selected = -1;
            input.removeAttribute('aria-activedescendant');
            for (const [i, name] of matches.entries()) {
                const option = document.createElement('li');
                option.id = `${list.id}-${i}`;
                option.setAttribute('role', 'option');
                option.setAttribute('aria-selected', 'false');
                const icon = document.createElement('i');
                icon.className = 'bi bi-search';
                icon.setAttribute('aria-hidden', 'true');
                const label = document.createElement('span');
                label.textContent = name;
                option.append(icon, label);
                // Không mất focus trước khi người dùng chọn bằng chuột.
                option.addEventListener('pointerdown', event => event.preventDefault());
                option.addEventListener('click', () => choose(name));
                list.append(option);
            }
            list.hidden = matches.length === 0;
            input.setAttribute('aria-expanded', String(!list.hidden));
        }

        input.addEventListener('input', render);
        input.addEventListener('focus', render);
        input.addEventListener('blur', close);
        input.addEventListener('keydown', event => {
            if (event.key === 'Escape') { close(); return; }
            if (list.hidden || !matches.length) return;
            if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
                event.preventDefault();
                const next = event.key === 'ArrowDown'
                    ? (selected + 1) % matches.length
                    : (selected <= 0 ? matches.length - 1 : selected - 1);
                highlight(next);
            } else if (event.key === 'Enter' && selected >= 0) {
                event.preventDefault();
                choose(matches[selected]);
            }
        });
        input.form?.addEventListener('submit', close);
    }

    document.querySelectorAll('[data-service-search]').forEach(attach);
})();
