(()=>{'use strict';const app=document.getElementById('signedInTools');if(!app)return;const csrf=app.querySelector('[name=__RequestVerificationToken]').value;let loading=false;async function count(path,id){const badge=document.getElementById(id);if(!badge)return;try{const r=await fetch(app.dataset.root+path,{headers:{'X-FixNear-CSRF':csrf},cache:'no-store'});if(!r.ok)throw Error();const n=Number((await r.json()).unreadCount);if(!Number.isFinite(n))throw Error();badge.hidden=n<=0;badge.textContent=n>99?'99+':String(n);badge.parentElement.setAttribute('aria-label',(id==='headerChatCount'?'Tin nhắn':'Thông báo')+`: ${n} chưa đọc`);}catch{badge.hidden=true;}}async function refresh(){if(loading||document.hidden)return;loading=true;try{await Promise.all([count('api/notifications/me/unread-count','headerNotificationCount'),...(app.dataset.chat==='true'?[count('api/conversations/unread-count','headerChatCount')]:[])]);}finally{loading=false;}}refresh();setInterval(refresh,30000);window.addEventListener('focus',refresh);window.addEventListener('fixnear:counts',refresh);})();

// Lấy tên và ảnh mới nhất từ hồ sơ, không lưu ảnh/token vào localStorage.
(async () => {
    const app = document.getElementById('signedInTools');
    const avatar = document.getElementById('headerAvatar');
    if (!app || !avatar) return;
    try {
        const response = await fetch(app.dataset.root + 'api/profile/me', {cache:'no-store', headers:{'X-FixNear-CSRF':app.querySelector('[name=__RequestVerificationToken]').value}});
        if (!response.ok) return;
        const profile = await response.json();
        if (profile.fullName) {
            const name = document.getElementById('headerUserName');
            name.textContent = profile.fullName.trim().split(/\s+/).slice(-2).join(' ');
            name.closest('button').title = profile.fullName;
        }
        if (!profile.avatarUrl) return;
        const url = new URL(profile.avatarUrl, location.href);
        if (!(url.origin === location.origin && /^\/api\/profile\/avatars\/[0-9a-f-]+$/i.test(url.pathname)) && url.protocol !== 'https:') return;
        const img = document.createElement('img');
        img.className = 'header-avatar-img';
        img.alt = '';
        img.referrerPolicy = 'no-referrer';
        img.onload = () => avatar.replaceChildren(img);
        img.src = url.href;
    } catch { /* Giữ biểu tượng mặc định khi API/ảnh không tải được. */ }
})();
