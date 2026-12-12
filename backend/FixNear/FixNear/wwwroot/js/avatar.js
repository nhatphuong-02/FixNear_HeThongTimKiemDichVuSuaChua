(() => { const p = document.getElementById('avatarPanel'); if (!p)
    return; const f = document.getElementById('avatarForm'), m = document.getElementById('avatarMessage'); async function run(method, body) { try {
    const r = await fetch(p.dataset.root + 'api/profile/avatar', { method, body, headers: { 'X-FixNear-CSRF': p.querySelector('[name=__RequestVerificationToken]').value } });
    if (!r.ok)
        throw Error((await r.json().catch(() => ({}))).message || 'Không thể cập nhật ảnh.');
    location.reload();
}
catch (e) {
    m.textContent = e.message;
} } f.onsubmit = e => { e.preventDefault(); run('POST', new FormData(f)); }; document.getElementById('avatarDelete').onclick = async () => { if (await window.fixnearConfirm('Bạn có muốn xóa ảnh đại diện?'))
    run('DELETE'); }; })();
