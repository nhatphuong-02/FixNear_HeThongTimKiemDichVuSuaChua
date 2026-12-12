(() => {
    'use strict';
    const nav = document.querySelector('.admin-navigation');
    if (!nav) return;
    const toggle = document.getElementById('adminMenuToggle');
    const overlay = document.getElementById('adminOverlay');
    function setMenu(open) {
        document.body.classList.toggle('admin-menu-open', open);
        toggle.setAttribute('aria-expanded', String(open));
        overlay.hidden = !open;
    }
    toggle.addEventListener('click', () => setMenu(overlay.hidden));
    overlay.addEventListener('click', () => setMenu(false));
    document.addEventListener('keydown', event => {
        if (event.key === 'Escape' && !overlay.hidden) setMenu(false);
    });
    matchMedia('(min-width: 1200px)').addEventListener('change', () => setMenu(false));
    // Giữ nhóm đang truy cập mở khi điều hướng hoặc tải lại trang.
    const current = new URL(location.href);
    const normalize = path => path.replace(/\/$/, '').replace(/\/index$/i, '').toLowerCase();
    const matches = [...nav.querySelectorAll('a[href]')].filter(link => {
        const url = new URL(link.href);
        return normalize(url.pathname) === normalize(current.pathname) &&
            [...url.searchParams].every(([key, value]) => current.searchParams.get(key) === value);
    }).sort((a, b) => b.href.length - a.href.length);
    let active = matches[0];
    if (!active && /\/admin\/directory\/detail$/i.test(current.pathname)) {
        const section = current.searchParams.get('section');
        active = [...nav.querySelectorAll('a[href]')].find(link => {
            const path = new URL(link.href).pathname;
            return path.toLowerCase().endsWith('/admin-' + section);
        });
    }
    if (active) {
        active.classList.add('active');
        active.setAttribute('aria-current', 'page');
        const group = active.closest('details');
        if (group) group.open = true;
        active.scrollIntoView({ block: 'nearest' });
    }
})();
