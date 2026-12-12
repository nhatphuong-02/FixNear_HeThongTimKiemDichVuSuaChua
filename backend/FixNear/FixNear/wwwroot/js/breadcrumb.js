(() => {
    'use strict';
    const nav = document.getElementById('fixnearBreadcrumb');
    const main = document.querySelector('.main-content');
    const current = nav?.querySelector('[data-breadcrumb-current]');
    if (!main || !current) return;
    // Các View có đường dẫn cha cụ thể (ví dụ hóa đơn theo yêu cầu) được ưu tiên.
    const local = main.querySelector('[data-local-breadcrumb]');
    const back = main.querySelector('a[data-breadcrumb-parent-link]');
    const oldParent = nav.querySelector('[data-breadcrumb-parent]');
    function addParent(link) {
        const li = document.createElement('li');
        li.className = 'breadcrumb-item';
        const a = document.createElement('a');
        a.href = link.href;
        a.textContent = link.textContent.replace(/^\s*←\s*|^\s*Quay lại\s*/i, '').trim() || 'Danh sách';
        li.append(a);
        current.before(li);
    }
    if (local || back) {
        oldParent?.remove();
        const links = [...(local ? local.querySelectorAll('a') : []), ...(back ? [back] : [])];
        const seen = new Set([...nav.querySelectorAll('a')].map(a => a.href));
        for (const link of links) {
            const url = new URL(link.href, location.href);
            if (url.origin !== location.origin || url.href === location.href ||
                seen.has(url.href)) continue;
            seen.add(url.href);
            addParent(link);
        }
    }
    const initialTitle = current.textContent;
    let dynamicParent;
    window.fixnearBreadcrumbDetail = (title, href, onBack) => {
        dynamicParent?.remove();
        dynamicParent = document.createElement('li');
        dynamicParent.className = 'breadcrumb-item';
        const a = document.createElement('a');
        a.href = href;
        a.textContent = initialTitle;
        if (onBack) a.addEventListener('click', e => { e.preventDefault(); onBack(); });
        dynamicParent.append(a);
        current.before(dynamicParent);
        current.textContent = title;
    };
    window.fixnearBreadcrumbReset = () => {
        dynamicParent?.remove();
        current.textContent = initialTitle;
    };
    // Không dùng history.back() để tránh quay về trang POST hoặc website ngoài.
    main.querySelectorAll('[data-local-breadcrumb], [data-breadcrumb-parent-link]').forEach(el => { el.hidden = true; });
})();
