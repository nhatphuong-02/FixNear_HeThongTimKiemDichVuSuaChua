(() => {
    'use strict';
    const app = document.getElementById('managedShops');
    if (!app) return;
    const token = app.querySelector('[name="__RequestVerificationToken"]')?.value;

    // API chỉ cho phép xem trước ảnh chưa công khai khi có quyền cửa hàng.
    // Không đưa JWT vào URL ảnh; dùng bridge và giải phóng blob sau khi tải.
    for (const img of app.querySelectorAll('img[data-shop-image]')) {
        const url = new URL(img.dataset.shopImage, document.baseURI);
        img.onerror = () => img.remove();
        if (app.dataset.auth === 'true' && token && url.origin === location.origin && url.pathname.startsWith('/api/shops/media/')) {
            fetch(url.href, { headers: { 'X-FixNear-CSRF': token }, credentials: 'same-origin', cache: 'no-store' })
                .then(response => {
                    if (!response.ok || !response.headers.get('Content-Type')?.startsWith('image/')) throw Error();
                    return response.blob();
                }).then(blob => {
                    const source = URL.createObjectURL(blob);
                    img.addEventListener('load', () => URL.revokeObjectURL(source), { once: true });
                    img.addEventListener('error', () => URL.revokeObjectURL(source), { once: true });
                    img.src = source;
                }).catch(() => img.remove());
        } else if (url.protocol === 'https:' || url.origin === location.origin) {
            img.src = url.href;
        } else img.remove();
    }
})();
