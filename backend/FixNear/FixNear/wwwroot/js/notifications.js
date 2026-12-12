(() => {
    'use strict';

    const app = document.getElementById('notificationsApp');
    if (!app) return;

    const $ = id => document.getElementById(id);
    const root = app.dataset.root;
    const csrf = app.querySelector('[name=__RequestVerificationToken]').value;
    const list = $('notificationList');
    const status = $('notificationStatus');
    let page = 1;
    let pages = 0;
    let filter = '';
    let generation = 0;

    function el(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    async function request(path, method = 'GET') {
        const response = await fetch(root + 'api/notifications/me' + path, {
            method,
            headers: { 'X-FixNear-CSRF': csrf },
            cache: 'no-store'
        });
        const data = await response.json().catch(() => ({}));
        if (!response.ok) throw Error(data.message || `Không thể tải thông báo (${response.status}).`);
        return data;
    }

    function notice(text) {
        status.textContent = text;
        status.className = text ? 'alert alert-danger' : '';
    }

    // RefType=2 thực sự trỏ đến RepairRequestId; 9 và 10 là hai loại hồ sơ bảo hành.
    function relatedLink(notification) {
        const targets = {
            2: ['Records/Detail/', 'Xem yêu cầu sửa chữa'],
            5: ['Records/QuoteDetail/', 'Xem báo giá'],
            6: ['Ledger/Detail?kind=invoices&id=', 'Xem hóa đơn'],
            7: ['Ledger/Detail?kind=payments&id=', 'Xem thanh toán'],
            9: ['WarrantyWeb/Detail/', 'Xem phiếu bảo hành'],
            10: ['WarrantyWeb/RequestDetail/', 'Xem yêu cầu bảo hành']
        };
        const target = targets[Number(notification.refType)];
        if (!target || !notification.refId) return null;
        const anchor = el('a', 'btn btn-secondary-fixnear btn-sm mt-2', target[1]);
        anchor.href = root + target[0] + encodeURIComponent(notification.refId);
        return anchor;
    }

    function renderNotification(notification) {
        const card = el('article', 'notification-card ' + (!notification.isRead ? 'unread' : ''));
        const icon = el('div', 'portal-icon');
        icon.append(el('i', 'bi ' + (notification.isRead ? 'bi-bell' : 'bi-bell-fill')));
        const content = el('div', 'flex-grow-1');
        const related = relatedLink(notification);
        const body = window.FixNearDisplay.systemText(notification.body);
        content.append(
            el('h2', 'h5', window.FixNearDisplay.systemText(notification.title) || 'Thông báo'),
            el('p', 'notification-body', body),
            el('small', 'notification-date', window.FixNearDisplay.dateTime(notification.createdAt))
        );
        if (related) {
            const actions = el('div');
            actions.append(related);
            content.append(actions);
        }
        card.append(icon, content);
        if (!notification.isRead) {
            const button = el('button', 'btn btn-secondary-fixnear btn-sm', 'Đánh dấu đã đọc');
            button.onclick = async () => {
                button.disabled = true;
                try {
                    await request('/' + encodeURIComponent(notification.userNotificationId) + '/read', 'PATCH');
                    await load(page);
                } catch (error) {
                    notice(error.message);
                    button.disabled = false;
                }
            };
            card.append(button);
        }
        return card;
    }

    async function load(requestedPage = 1) {
        const stamp = ++generation;
        notice('');
        try {
            const query = new URLSearchParams({ page: requestedPage, pageSize: 15 });
            if (filter !== '') query.set('isRead', filter);
            const [data, count] = await Promise.all([request('?' + query), request('/unread-count')]);
            if (stamp !== generation) return;
            if (requestedPage > 1 && requestedPage > data.totalPages) return load(Math.max(1, data.totalPages));
            page = requestedPage;
            pages = data.totalPages;
            list.replaceChildren();
            $('notificationSummary').textContent = `Bạn có ${count.unreadCount} thông báo chưa đọc.`;
            $('readAll').disabled = count.unreadCount === 0;
            window.dispatchEvent(new Event('fixnear:counts'));
            for (const notification of data.data || []) list.append(renderNotification(notification));
            if (!data.data?.length) list.append(el('div', 'shop-empty', 'Không có thông báo trong mục này.'));
            $('notificationPage').textContent = `Trang ${page} / ${Math.max(1, pages)}`;
            $('notificationPrev').disabled = page <= 1;
            $('notificationNext').disabled = page >= pages;
        } catch (error) {
            if (stamp === generation) notice(error.message);
        }
    }

    for (const button of app.querySelectorAll('[data-filter]')) {
        button.onclick = () => {
            filter = button.dataset.filter;
            for (const other of app.querySelectorAll('[data-filter]')) {
                other.classList.toggle('btn-fixnear', other === button);
                other.classList.toggle('btn-outline-fixnear', other !== button);
            }
            load();
        };
    }
    $('notificationPrev').onclick = () => load(page - 1);
    $('notificationNext').onclick = () => load(page + 1);
    $('readAll').onclick = async () => {
        try {
            $('readAll').disabled = true;
            await request('/read-all', 'PATCH');
            await load(page);
        } catch (error) {
            notice(error.message);
            $('readAll').disabled = false;
        }
    };
    load();
})();
