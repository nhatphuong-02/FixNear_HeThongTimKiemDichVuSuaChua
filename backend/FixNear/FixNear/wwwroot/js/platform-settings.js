(() => {
    'use strict';
    const app = document.getElementById('platformSettings');
    if (!app) return;
    const $ = id => document.getElementById(id);
    const amount = $('platformAmount');
    const csrf = app.querySelector('[name="__RequestVerificationToken"]').value;
    let saved = null;
    let busy = false;

    function controls() {
        amount.disabled = $('platformSave').disabled = $('platformReset').disabled = busy || saved === null;
    }
    function notify(text, error = false) {
        $('platformStatus').className = `alert alert-${error ? 'danger' : 'success'}`;
        $('platformStatus').textContent = text;
    }
    async function api(method, body) {
        const response = await fetch(app.dataset.root + 'api/fees/platform', {
            method, cache: 'no-store', credentials: 'same-origin',
            headers: { 'Content-Type': 'application/json', 'X-FixNear-CSRF': csrf },
            ...(body === undefined ? {} : { body: JSON.stringify(body) })
        });
        const data = await response.json().catch(() => null);
        if (!response.ok || !data) throw Error(data?.message || 'Không thể truy cập cấu hình phí nền tảng.');
        return data;
    }
    function render(data) {
        if (data.amount == null || !Number.isFinite(Number(data.amount))) throw Error('Mức phí trả về không hợp lệ.');
        saved = Number(data.amount);
        amount.value = saved;
        $('platformCurrent').textContent = saved.toLocaleString('vi-VN') + ' đ';
    }
    async function load() {
        busy = true;
        controls();
        try { render(await api('GET')); }
        catch (error) { $('platformCurrent').textContent = 'Chưa có thông tin'; notify(error.message, true); }
        finally { busy = false; controls(); }
    }
    $('platformReset').addEventListener('click', () => { if (saved !== null) amount.value = saved; });
    $('platformForm').addEventListener('submit', async event => {
        event.preventDefault();
        if (busy || saved === null) return;
        const value = Number(amount.value);
        if (!amount.value.trim() || !Number.isInteger(value) || value < 0 || value > 10000000) return;
        busy = true;
        controls();
        try {
            if (!await window.fixnearConfirm(`Lưu phí nền tảng ${value.toLocaleString('vi-VN')} đ cho toàn hệ thống?`)) return;
            render(await api('PUT', { amount: value }));
            notify('Đã cập nhật mức phí nền tảng.');
        } catch (error) { notify(error.message, true); }
        finally { busy = false; controls(); }
    });
    load();
})();
