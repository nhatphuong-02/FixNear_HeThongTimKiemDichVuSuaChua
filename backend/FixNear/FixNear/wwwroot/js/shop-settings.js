(() => {
    'use strict';

    const app = document.getElementById('travelSettings');
    const shop = document.getElementById('travelShop');
    if (!app || !shop) return;

    const $ = id => document.getElementById(id);
    const csrf = app.querySelector('[name="__RequestVerificationToken"]').value;
    const amount = $('travelAmount');
    const root = app.dataset.root;
    let saved = null;
    let busy = false;

    function notify(text = '', error = false) {
        const box = $('travelStatus');
        box.className = text ? `alert alert-${error ? 'danger' : 'success'}` : '';
        box.textContent = text;
    }

    function controls() {
        const canEdit = !busy && saved !== null && shop.selectedOptions[0]?.dataset.edit === 'true';
        shop.disabled = busy;
        amount.disabled = $('travelSave').disabled = $('travelReset').disabled = !canEdit;
    }

    async function api(method, body) {
        const response = await fetch(root + 'api/fees/shops/' + encodeURIComponent(shop.value), {
            method, cache: 'no-store', credentials: 'same-origin',
            headers: { 'X-FixNear-CSRF': csrf, 'Content-Type': 'application/json' },
            ...(body === undefined ? {} : { body: JSON.stringify(body) })
        });
        const data = await response.json().catch(() => null);
        if (!response.ok || !data) throw Error(data?.message || 'Không thể truy cập hoặc cập nhật mức phí của cửa hàng này.');
        return data;
    }

    function render(data) {
        saved = Number(data.travelFee);
        if (!Number.isFinite(saved)) throw Error('Mức phí trả về không hợp lệ.');
        amount.value = saved;
        $('travelCurrent').textContent = saved.toLocaleString('vi-VN') + ' đ';
    }

    async function load() {
        if (busy) return;
        busy = true; saved = null; controls(); notify();
        $('travelCurrent').textContent = 'Đang tải…';
        amount.value = '';
        const url = new URL(location.href);
        url.searchParams.set('shopId', shop.value);
        history.replaceState(null, '', url);
        const policy = new URL($('travelPolicyLink').href);
        policy.searchParams.set('shopId', shop.value);
        $('travelPolicyLink').href = policy.href;
        try {
            render(await api('GET'));
            if (shop.selectedOptions[0]?.dataset.edit !== 'true') notify('Cửa hàng chưa đủ điều kiện cập nhật. Bạn vẫn có thể xem mức phí hiện tại.');
        } catch (error) {
            $('travelCurrent').textContent = 'Chưa có thông tin';
            notify(error.message, true);
        } finally { busy = false; controls(); }
    }

    shop.addEventListener('change', load);
    $('travelReset').addEventListener('click', () => { if (saved !== null) amount.value = saved; });
    $('travelForm').addEventListener('submit', async event => {
        event.preventDefault();
        if (busy || saved === null || amount.disabled) return;
        const value = Number(amount.value);
        if (!Number.isInteger(value) || value < 0 || value > 10000000) { notify('Mức phí không hợp lệ.', true); return; }
        busy = true; controls();
        try {
            if (!await window.fixnearConfirm('Lưu phí di chuyển ' + value.toLocaleString('vi-VN') + ' đ cho cửa hàng đã chọn?')) return;
            render(await api('PUT', { amount: value }));
            notify('Đã cập nhật mức phí di chuyển.');
        } catch (error) { notify(error.message, true); }
        finally { busy = false; controls(); }
    });
    load();
})();
