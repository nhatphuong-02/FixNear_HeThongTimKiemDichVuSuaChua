(() => {
    'use strict';
    const dialog = document.getElementById('fixnearConfirmDialog');
    if (!dialog) return;
    const yes = document.getElementById('fixnearConfirmYes');
    const message = document.getElementById('fixnearConfirmMessage');
    const approved = new WeakSet();
    let pending = false;

    // Chỉ mở một hộp thoại tại một thời điểm. Đóng hoặc Escape tương đương hủy.
    window.fixnearConfirm = (text) => {
        if (pending || !window.bootstrap?.Modal) return Promise.resolve(false);
        pending = true;
        message.textContent = text || 'Bạn có muốn thực hiện thao tác này?';
        const modal = bootstrap.Modal.getOrCreateInstance(dialog);
        return new Promise(resolve => {
            let accepted = false;
            const accept = () => { accepted = true; modal.hide(); };
            yes.addEventListener('click', accept, { once: true });
            dialog.addEventListener('hidden.bs.modal', () => {
                yes.removeEventListener('click', accept);
                pending = false;
                resolve(accepted);
            }, { once: true });
            modal.show();
        });
    };

    // Form MVC giữ nguyên validation, CSRF và nút submit ban đầu.
    document.addEventListener('submit', async event => {
        const form = event.target;
        if (!(form instanceof HTMLFormElement) || form.hasAttribute('data-ledger-api')) return;
        const path = new URL(form.action, location.href).pathname;
        const logout = /\/Account\/Logout(All)?\/?$/i.test(path);
        if (!form.dataset.confirm && !logout) return;
        if (approved.has(form)) { approved.delete(form); return; }
        if (event.defaultPrevented) return;
        event.preventDefault();
        const submitter = event.submitter;
        const text = logout ? (/LogoutAll/i.test(path) ? 'Bạn có muốn đăng xuất tất cả phiên đăng nhập?' : 'Bạn có muốn đăng xuất?') : form.dataset.confirm;
        if (await window.fixnearConfirm(text)) {
            approved.add(form);
            try { form.requestSubmit(submitter || undefined); }
            finally { approved.delete(form); }
        }
    });
})();
