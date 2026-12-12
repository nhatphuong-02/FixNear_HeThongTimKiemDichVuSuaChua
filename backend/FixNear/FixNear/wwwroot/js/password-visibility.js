(() => {
    'use strict';

    // Một nút hiện/ẩn cho mỗi ô mật khẩu, kể cả form được tạo động.
    function attach(input) {
        if (input.dataset.visibilityReady || input.closest('.password-field')) return;
        input.dataset.visibilityReady = 'true';

        const wrapper = document.createElement('div');
        wrapper.className = 'password-field';
        for (const name of [...input.classList]) {
            if (/^mb-\d$/.test(name)) {
                wrapper.classList.add(name);
                input.classList.remove(name);
            }
        }
        input.before(wrapper);
        wrapper.append(input);

        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'password-toggle';
        const icon = document.createElement('i');
        icon.setAttribute('aria-hidden', 'true');
        button.append(icon);

        function sync() {
            const visible = input.type === 'text';
            const title = visible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu';
            icon.className = visible ? 'bi bi-eye-slash' : 'bi bi-eye';
            button.setAttribute('aria-label', title);
            button.title = title;
            button.setAttribute('aria-pressed', String(visible));
        }

        button.addEventListener('click', () => {
            input.type = input.type === 'password' ? 'text' : 'password';
            sync();
        });
        input.form?.addEventListener('reset', () => {
            input.type = 'password';
            sync();
        });
        wrapper.append(button);
        sync();
    }

    function scan(root) {
        if (root instanceof HTMLInputElement && root.type === 'password') attach(root);
        root.querySelectorAll?.('input[type="password"]').forEach(attach);
    }

    scan(document);
    new MutationObserver(records => {
        for (const record of records) {
            for (const node of record.addedNodes) {
                if (node.nodeType === 1) scan(node);
            }
        }
    }).observe(document.body, { childList: true, subtree: true });
})();
