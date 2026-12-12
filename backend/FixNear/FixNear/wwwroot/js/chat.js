(() => {
    'use strict';
    const app = document.getElementById('chatApp');
    if (!app) return;

    const root = app.dataset.root;
    const csrf = app.querySelector('[name=__RequestVerificationToken]').value;
    const $ = id => document.getElementById(id);
    const mode = app.dataset.mode;
    const msg = $('messageList');
    let selected = null;
    let listPage = 1;
    let messagePage = 1;
    const seen = new Set();
    let urls = [];
    let polling = false;
    let pageLeaving = false;

    function el(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    function notice(text, error = false) {
        $('chatStatus').textContent = text;
        $('chatStatus').className = text ? 'alert ' + (error ? 'alert-danger' : 'alert-info') : '';
    }

    async function req(path, method = 'GET', body) {
        const headers = { 'X-FixNear-CSRF': csrf };
        const options = { method, headers, cache: 'no-store' };
        if (body instanceof FormData) options.body = body;
        else if (body !== undefined) {
            headers['Content-Type'] = 'application/json';
            options.body = JSON.stringify(body);
        }
        const response = await fetch(root + path, options);
        if (!response.ok) {
            const error = await response.json().catch(() => ({}));
            throw Error(error.message || ({
                401: 'Phiên đăng nhập đã hết hạn.',
                403: 'Bạn không có quyền thực hiện thao tác này.',
                404: 'Không tìm thấy dữ liệu trong phạm vi quyền.'
            }[response.status] || 'Không thể thực hiện thao tác.'));
        }
        return response;
    }

    async function json(path, method, body) {
        return (await req(path, method, body)).json();
    }

    const time = value => value ? window.FixNearDisplay.dateTime(value) : '';

    function conversationTitle(conversation) {
        return (conversation.members || [])
            .filter(member => String(member.userId) !== app.dataset.user)
            .map(member => member.fullName).filter(Boolean).join(' · ') || 'Hội thoại sửa chữa';
    }

    async function list(page = 1) {
        const more = $('chatMore');
        more.disabled = true;
        try {
            const result = await json('api/conversations?page=' + page + '&pageSize=20');
            listPage = page;
            const container = $('chatList');
            if (page === 1) container.replaceChildren();
            for (const conversation of result.data || []) {
                const link = el('a', 'portal-tile chat-list-item');
                link.href = root + 'Chat/Conversation/' + encodeURIComponent(conversation.conversationId);
                const icon = el('span', 'portal-icon');
                icon.append(el('i', 'bi bi-chat-dots'));
                const content = el('div', 'flex-grow-1');
                const title = el('h3', '', 'Hội thoại sửa chữa');
                const last = conversation.lastMessage;
                content.append(title,
                    el('p', 'chat-preview', last?.content || (last ? 'Tin nhắn hình ảnh' : 'Chưa có tin nhắn')),
                    el('small', '', time(last?.createdAt || conversation.createdAt)));
                link.append(icon, content, el('i', 'bi bi-chevron-right'));
                container.append(link);
                json('api/conversations/' + encodeURIComponent(conversation.conversationId))
                    .then(data => { title.textContent = conversationTitle(data); }).catch(() => {});
            }
            if (!result.data?.length && page === 1) {
                container.append(el('p', 'shop-empty', 'Chưa có hội thoại. Chọn Mở hội thoại để trao đổi về yêu cầu sửa chữa.'));
            }
            more.hidden = page >= result.totalPages;
            notice('');
        } catch (error) {
            notice(error.message, true);
        } finally {
            more.disabled = false;
        }
    }

    // Ảnh riêng tư phải được lấy qua API có CSRF, không dùng URL lưu trong DB.
    function attachmentImage(attachment, conversationId) {
        const frame = el('div', 'chat-attachment');
        const image = el('img', 'chat-attachment-image');
        const status = el('span', 'chat-attachment-status', 'Đang tải ảnh…');
        image.alt = 'Ảnh trong hội thoại';
        image.decoding = 'async';
        image.src = root + 'images/message-image-unavailable.svg';
        frame.append(image, status);
        let objectUrl;
        function fallback() {
            if (objectUrl) {
                URL.revokeObjectURL(objectUrl);
                urls = urls.filter(url => url !== objectUrl);
                objectUrl = undefined;
            }
            image.onerror = null;
            image.onload = null;
            image.src = root + 'images/message-image-unavailable.svg';
            image.alt = 'Ảnh không khả dụng';
            status.textContent = 'Không thể tải ảnh';
            frame.classList.add('chat-attachment-error');
        }
        (async () => {
            try {
                const attachmentId = Number(attachment.messageAttachmentId);
                if (!Number.isSafeInteger(attachmentId) || attachmentId <= 0) throw Error();
                const response = await req(`api/conversations/${conversationId}/attachments/${attachmentId}`);
                const mime = (response.headers.get('content-type') || '').split(';')[0].toLowerCase();
                if (!['image/jpeg', 'image/png'].includes(mime)) throw Error();
                const blob = await response.blob();
                if (!blob.size || blob.size > 5 * 1024 * 1024) throw Error();
                if (pageLeaving) return;
                objectUrl = URL.createObjectURL(blob);
                urls.push(objectUrl);
                image.onload = () => { status.hidden = true; };
                image.onerror = fallback;
                image.src = objectUrl;
            } catch {
                fallback();
            }
        })();
        return frame;
    }
    function bubble(message, conversationId) {
        const own = String(message.senderUserId) === app.dataset.user;
        const bubble = el('article', 'chat-bubble' + (own ? ' chat-own' : ''));
        bubble.append(el('strong', 'd-block', message.senderName || 'Người gửi'));
        if (message.content) bubble.append(el('p', 'mb-1', message.content));
        for (const attachment of message.attachments || []) {
            bubble.append(attachmentImage(attachment, conversationId));
        }
        bubble.append(el('small', 'd-block', time(message.createdAt)));
        return bubble;
    }

    // Lấy tin nhắn mới nhất và bổ sung tin cũ mà không nhảy vị trí đang đọc.
    async function load(page = 1, older = false) {
        if (!selected || polling || pageLeaving) return;
        polling = true;
        const id = selected;
        try {
            const result = await json(`api/conversations/${id}/messages?page=${page}&pageSize=20`);
            const rows = (result.data || []).slice().reverse();
            const fragment = document.createDocumentFragment();
            for (const message of rows) {
                if (seen.has(message.messageId)) continue;
                seen.add(message.messageId);
                fragment.append(bubble(message, id));
            }
            if (older) {
                const height = msg.scrollHeight;
                msg.prepend(fragment);
                msg.scrollTop += msg.scrollHeight - height;
                messagePage = page;
            } else {
                const bottom = msg.scrollHeight - msg.scrollTop - msg.clientHeight < 100 || seen.size <= 20;
                msg.append(fragment);
                if (bottom) msg.scrollTop = msg.scrollHeight;
            }
            $('olderMessages').hidden = messagePage >= result.totalPages;
            if (page === 1 && rows.length) {
                // Lỗi đánh dấu đã đọc không được làm mất tin nhắn đang hiển thị.
                await req(`api/conversations/${id}/read`, 'PATCH')
                    .then(() => window.dispatchEvent(new Event('fixnear:counts')))
                    .catch(() => {});
            }
        } catch (error) {
            notice(error.message, true);
        } finally {
            polling = false;
        }
    }

    async function open(id) {
        try {
            const conversation = await json(`api/conversations/${id}`);
            selected = id;
            $('chatTitle').textContent = conversationTitle(conversation);
            $('messageForm').hidden = false;
            notice('');
            await load();
        } catch (error) {
            notice(error.message, true);
            $('chatTitle').textContent = 'Không thể mở hội thoại';
        }
    }

    if (mode === 'list') {
        $('chatRefresh').onclick = () => list(1);
        $('chatMore').onclick = () => list(listPage + 1);
        list();
        return;
    }

    if (mode === 'create') {
        const select = $('repairSelect');
        const input = $('repairRequestId');
        select.onchange = () => { input.value = select.value; };
        json('Chat/EligibleRepairs').then(rows => {
            for (const row of rows) {
                const option = el('option', '', [row.shopName, (row.services || []).join(', '), row.customerName, time(row.createdAt)].filter(Boolean).join(' · '));
                option.value = row.repairRequestId;
                select.append(option);
            }
            if (input.value) select.value = input.value;
            input.value = select.value;
        }).catch(error => notice(error.message, true));
        $('createChat').onsubmit = async event => {
            event.preventDefault();
            const button = event.currentTarget.querySelector('button');
            button.disabled = true;
            try {
                const conversation = await json('api/conversations', 'POST', { repairRequestId: Number(select.value) });
                location.href = root + 'Chat/Conversation/' + encodeURIComponent(conversation.conversationId);
            } catch (error) {
                notice(error.message, true);
                button.disabled = false;
            }
        };
        return;
    }

    $('olderMessages').onclick = () => load(messagePage + 1, true);
    $('toggleAttachment').onclick = () => {
        const form = $('attachmentForm');
        form.hidden = !form.hidden;
        $('toggleAttachment').setAttribute('aria-expanded', String(!form.hidden));
    };

    $('messageForm').onsubmit = async event => {
        event.preventDefault();
        if (!selected) return;
        const button = event.currentTarget.querySelector('[type=submit]');
        button.disabled = true;
        try {
            await json(`api/conversations/${selected}/messages`, 'POST', { content: $('chatText').value });
            $('chatText').value = '';
            notice('');
            await load();
        } catch (error) {
            notice(error.message, true);
        } finally {
            button.disabled = false;
        }
    };

    $('attachmentForm').onsubmit = async event => {
        event.preventDefault();
        const file = $('chatFile').files[0];
        if (!selected || !file) return;
        if (!file.size || file.size > 5 * 1024 * 1024) {
            notice('Ảnh phải lớn hơn 0 và tối đa 5 MB.', true);
            return;
        }
        if (!['image/jpeg', 'image/png'].includes(file.type)) {
            notice('Chỉ hỗ trợ ảnh JPEG hoặc PNG.', true);
            return;
        }
        const data = new FormData();
        data.append('file', file);
        const button = event.currentTarget.querySelector('button');
        button.disabled = true;
        try {
            await req(`api/conversations/${selected}/attachments`, 'POST', data);
            $('chatFile').value = '';
            $('attachmentForm').hidden = true;
            $('toggleAttachment').setAttribute('aria-expanded', 'false');
            notice('');
            await load();
        } catch (error) {
            notice(error.message, true);
        } finally {
            button.disabled = false;
        }
    };

    open(Number(app.dataset.conversation));
    const timer = setInterval(() => {
        if (!document.hidden && selected) load();
    }, 7000);
    window.addEventListener('pagehide', () => {
        pageLeaving = true;
        clearInterval(timer);
        urls.forEach(url => URL.revokeObjectURL(url));
        urls = [];
    });
    window.addEventListener('pageshow', event => {
        if (event.persisted) location.reload();
    });
})();
