(() => {
    'use strict';

    const input = document.getElementById('functionSearchInput');
    const panel = document.getElementById('functionSearchPanel');
    const results = document.getElementById('functionSearchResults');
    const empty = document.getElementById('functionSearchEmpty');
    const status = document.getElementById('functionSearchStatus');

    if (!input || !panel || !results || !empty || !status) return;

    // Bỏ dấu tiếng Việt để hỗ trợ các từ khóa như "bao gia", "hoa don".
    function normalize(value) {
        return value.toLocaleLowerCase('vi')
            .normalize('NFD')
            .replace(/[\u0300-\u036f]/g, '')
            .replace(/đ/g, 'd')
            .replace(/\s+/g, ' ')
            .trim();
    }

    function labelOf(element) {
        return element?.textContent.replace(/\s+/g, ' ').trim() || '';
    }

    // Dùng chính các liên kết được Razor render theo quyền hiện tại.
    // Bao gồm các nhóm đang đóng, nhưng không lấy API, dữ liệu hay ID bản ghi.
    function collectFunctions() {
        const selectors = [
            '.fixnear-main-nav a[href]',
            '.admin-navigation a[href]',
            '.workspace-menu .function-menu-items a[href]',
            '.signed-in-tools > a[href]',
            '.signed-in-tools > .dropdown:not(.workspace-dropdown) .dropdown-menu a[href]',
            '.fixnear-nav-tools > .d-flex a[href]'
        ];
        const functions = new Map();

        for (const link of document.querySelectorAll(selectors.join(', '))) {
            if (link.matches('.disabled, [aria-disabled="true"]')) continue;

            const title = link.getAttribute('aria-label') || labelOf(link);
            if (!title) continue;

            const rawUrl = link.getAttribute('href');
            if (!rawUrl || rawUrl.startsWith('#')) continue;

            const url = new URL(rawUrl, document.baseURI);
            if (url.origin !== location.origin || !['http:', 'https:'].includes(url.protocol)) continue;

            const group = link.closest('.function-menu-group');
            const summary = group?.querySelector('summary');
            const groupName = labelOf(summary) ||
                (link.closest('.account-dropdown') ? 'Tài khoản' : 'Điều hướng');
            const icon = link.querySelector('.bi') || summary?.querySelector('.bi');
            const key = url.pathname + url.search + url.hash;

            if (functions.has(key)) {
                // Cùng trang có thể xuất hiện ở Navigation và menu nghiệp vụ.
                const existing = functions.get(key);
                existing.aliases += ` ${normalize(title)} ${normalize(groupName)}`;
                continue;
            }

            functions.set(key, {
                title,
                group: groupName,
                url: url.href,
                icon: icon ? [...icon.classList].find(name => name.startsWith('bi-')) : 'bi-arrow-up-right',
                aliases: normalize(`${title} ${groupName}`)
            });
        }

        return [...functions.values()];
    }

    let matches = [];
    let selected = -1;

    function close() {
        panel.hidden = true;
        input.setAttribute('aria-expanded', 'false');
        input.removeAttribute('aria-activedescendant');
        status.textContent = '';
        selected = -1;
    }

    function openFunction(item) {
        if (!item) return;
        close();
        location.assign(item.url);
    }

    function highlight(index) {
        selected = index;
        for (const [i, option] of [...results.children].entries()) {
            option.setAttribute('aria-selected', String(i === selected));
        }
        const active = results.children[selected];
        if (active) {
            input.setAttribute('aria-activedescendant', active.id);
            active.scrollIntoView({ block: 'nearest' });
        }
    }

    function rank(item, query) {
        const title = normalize(item.title);
        if (title === query) return 0;
        if (title.startsWith(query)) return 1;
        if (title.includes(query)) return 2;
        if (item.aliases.includes(query)) return 3;
        if (query.split(' ').every(word => item.aliases.includes(word))) return 4;
        return -1;
    }

    function render() {
        const query = normalize(input.value);
        if (!query) {
            close();
            return;
        }

        matches = collectFunctions()
            .map(item => ({ item, score: rank(item, query) }))
            .filter(entry => entry.score >= 0)
            .sort((a, b) => a.score - b.score || a.item.title.localeCompare(b.item.title, 'vi'))
            .slice(0, 10)
            .map(entry => entry.item);

        results.replaceChildren();
        selected = -1;
        input.removeAttribute('aria-activedescendant');

        for (const [index, item] of matches.entries()) {
            const option = document.createElement('li');
            option.id = `functionSearchOption-${index}`;
            option.setAttribute('role', 'option');
            option.setAttribute('aria-selected', 'false');

            const icon = document.createElement('i');
            icon.className = `bi ${item.icon || 'bi-arrow-up-right'} function-result-icon`;
            icon.setAttribute('aria-hidden', 'true');

            const text = document.createElement('span');
            text.className = 'function-result-text';
            const title = document.createElement('strong');
            title.textContent = item.title;
            const group = document.createElement('small');
            group.textContent = item.group;
            text.append(title, group);

            const arrow = document.createElement('i');
            arrow.className = 'bi bi-chevron-right function-result-arrow';
            arrow.setAttribute('aria-hidden', 'true');

            option.append(icon, text, arrow);
            option.addEventListener('pointerdown', event => event.preventDefault());
            option.addEventListener('click', () => openFunction(item));
            results.append(option);
        }

        empty.hidden = matches.length !== 0;
        panel.hidden = false;
        input.setAttribute('aria-expanded', 'true');
        status.textContent = `${matches.length} chức năng phù hợp`;
    }

    input.addEventListener('input', render);
    input.addEventListener('focus', render);
    input.addEventListener('blur', close);
    input.addEventListener('keydown', event => {
        if (event.key === 'Escape') {
            close();
            return;
        }
        if (event.isComposing || panel.hidden || matches.length === 0) return;

        if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
            event.preventDefault();
            const next = event.key === 'ArrowDown'
                ? (selected + 1) % matches.length
                : (selected <= 0 ? matches.length - 1 : selected - 1);
            highlight(next);
        } else if (event.key === 'Enter') {
            event.preventDefault();
            openFunction(matches[selected < 0 ? 0 : selected]);
        }
    });
})();
