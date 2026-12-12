(() => {
    'use strict';
    // Chỉ gửi phương thức đăng nhập đang được chọn.
    const login = document.getElementById('loginForm');
    if (login) {
        const sync = () => {
            const phone = login.querySelector('[name="loginMethod"]:checked')?.value === 'phone';
            for (const [id, active] of [['loginEmail', !phone], ['loginPhone', phone]]) {
                const group = document.getElementById(id);
                const input = group.querySelector('input');
                group.hidden = !active;
                input.disabled = !active;
                input.required = active;
            }
        };
        login.querySelectorAll('[name="loginMethod"]').forEach(radio => radio.addEventListener('change', sync));
        sync();
    }

    // Điểm đánh giá: năm biểu tượng sao có thể hiển thị phần lẻ.
    function stars(value) {
        const n = Number(value);
        const node = document.createElement('span');
        node.className = 'rating-stars';
        if (value == null || value === '' || !Number.isFinite(n) || n <= 0 || n > 5) {
            node.textContent = 'Chưa có đánh giá';
            return node;
        }
        node.setAttribute('aria-label', `${n} trên 5 sao`);
        for (let i = 1; i <= 5; i++) {
            const icon = document.createElement('i');
            icon.className = 'bi ' + (n >= i ? 'bi-star-fill' : n >= i - 0.5 ? 'bi-star-half' : 'bi-star');
            icon.setAttribute('aria-hidden', 'true');
            node.append(icon);
        }
        const score = document.createElement('span');
        score.className = 'rating-score';
        score.textContent = new Intl.NumberFormat('vi-VN', {maximumFractionDigits: 2}).format(n) + '/5';
        node.append(score);
        return node;
    }
    window.fixnearStars = stars;
    function renderRatings(root) {
        if (root instanceof Element && root.matches('[data-rating]') && !root.dataset.ratingReady) {
            root.dataset.ratingReady = 'true';
            root.replaceChildren(stars(root.dataset.rating));
        }
        root.querySelectorAll?.('[data-rating]:not([data-rating-ready])').forEach(renderRatings);
    }
    renderRatings(document);
    new MutationObserver(records => records.forEach(record => record.addedNodes.forEach(node => {
        if (node.nodeType === 1) renderRatings(node);
    }))).observe(document.body, {childList:true, subtree:true});

    // Giữ input radio để có thể thao tác bằng bàn phím, tô sáng các sao đã chọn.
    document.querySelectorAll('.rating-options').forEach(group => {
        const inputs = [...group.querySelectorAll('input[type="radio"]')];
        const paint = value => inputs.forEach(input => {
            const icon = input.parentElement.querySelector('i');
            const active = Number(input.value) <= value;
            input.parentElement.classList.toggle('rating-active', active);
            if (icon) icon.className = 'bi ' + (active ? 'bi-star-fill' : 'bi-star');
        });
        const selected = () => Number(inputs.find(input => input.checked)?.value || 0);
        inputs.forEach(input => {
            input.addEventListener('change', () => paint(selected()));
            input.parentElement.addEventListener('mouseenter', () => paint(Number(input.value)));
        });
        group.addEventListener('mouseleave', () => paint(selected()));
        paint(selected());
    });
})();
