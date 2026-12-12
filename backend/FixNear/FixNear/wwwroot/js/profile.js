(() => {
    'use strict';
    const form = document.querySelector('#profileEdit, #securityForm');
    if (!form) return;
    const $ = id => document.getElementById(id);
    const value = id => $(id).value;
    const csrf = form.querySelector('[name="__RequestVerificationToken"]').value;
    const kind = form.dataset.kind;
    function show(message, error = false) {
        $('profileStatus').className = 'mt-3 alert ' + (error ? 'alert-danger' : 'alert-success');
        $('profileStatus').textContent = message;
    }
    async function request(path, method, body) {
        const headers = { 'X-FixNear-CSRF': csrf, 'RequestVerificationToken': csrf };
        const options = { method, headers, cache: 'no-store' };
        if (body instanceof FormData) options.body = body;
        else if (body !== undefined) {
            headers['Content-Type'] = 'application/json';
            options.body = JSON.stringify(body);
        }
        const response = await fetch(form.dataset.root + path, options);
        const data = await response.json().catch(() => ({}));
        if (!response.ok) throw Error(data.message || 'Không thể thực hiện thao tác.');
        return data;
    }
    if (kind) {
        $('sendOtp').onclick = async () => {
            if (kind === 'email' && !$('newEmail').reportValidity()) return;
            $('sendOtp').disabled = true;
            try {
                const result = await request(`api/account-security/${kind}/request-otp`, 'POST', kind === 'email' ? { newEmail: value('newEmail') } : undefined);
                show(result.message || 'Đã gửi OTP.');
            } catch (error) { show(error.message, true); }
            finally { $('sendOtp').disabled = false; }
        };
    }
    const choices = [...form.querySelectorAll('[name=serviceIds]')];
    const initial = new Set(choices.filter(x => x.checked).map(x => x.value));
    const changed = () => choices.some(x => x.checked !== initial.has(x.value));
    const evidence = $('evidence');
    if (evidence) {
        const refresh = () => {
            $('specializationEvidence').hidden = !changed();
            evidence.required = changed();
            evidence.disabled = !changed();
            if (!changed()) evidence.setCustomValidity('');
            form.querySelector('[type=submit]').textContent = changed() ? 'Gửi hồ sơ xét duyệt' : 'Lưu thay đổi';
        };
        choices.forEach(x => x.addEventListener('change', refresh));
        let previews = [];
        evidence.addEventListener('change', () => {
            previews.forEach(URL.revokeObjectURL);
            previews = [];
            $('evidencePreview').replaceChildren();
            const files = [...evidence.files];
            evidence.setCustomValidity(files.length > 5 || files.some(f => f.size > 5 * 1024 * 1024 || !['image/png','image/jpeg'].includes(f.type))
                ? 'Chỉ chọn tối đa 5 ảnh PNG/JPEG, mỗi ảnh không quá 5 MB.' : '');
            if (!evidence.validity.valid) { evidence.reportValidity(); return; }
            for (const file of files) {
                const img = document.createElement('img');
                img.src = URL.createObjectURL(file);
                previews.push(img.src);
                img.alt = file.name;
                img.className = 'rounded border';
                img.style.cssText = 'width:100px;height:100px;object-fit:cover';
                $('evidencePreview').append(img);
            }
        });
        refresh();
    }
    form.onsubmit = async event => {
        event.preventDefault();
        if (!form.reportValidity()) return;
        const button = form.querySelector('[type=submit]');
        button.disabled = true;
        try {
            let path, body, method = 'PUT';
            if (kind) {
                path = `api/account-security/${kind}`;
                body = { otp: value('otp') };
                if (kind === 'password') Object.assign(body, { currentPassword: value('currentPassword'), newPassword: value('newPassword') });
                if (kind === 'email') body.newEmail = value('newEmail');
                if (kind === 'phone') body.newPhone = value('newPhone');
            } else if (['1', '2'].includes(form.dataset.role)) {
                path = form.dataset.role === '2' ? 'Profile/EditManager' : 'api/customers/me/profile';
                if (form.dataset.role === '2') method = 'POST';
                body = { fullName: value('fullName'), dateOfBirth: value('dateOfBirth') || null, gender: value('gender') === '' ? null : Number(value('gender')) };
            } else {
                path = 'api/technician/me/profile';
                body = { experienceYears: value('experienceYears') === '' ? null : Number(value('experienceYears')), introduction: value('introduction') || null, serviceIds: [...form.querySelectorAll('[name=serviceIds]:checked')].map(x => Number(x.value)) };
            }
            if (evidence && changed()) {
                if (!body.serviceIds.length) throw Error('Cần chọn ít nhất một chuyên môn.');
                const files = [...evidence.files];
                if (files.length < 1 || files.length > 5 || files.some(f => f.size <= 0 || f.size > 5 * 1024 * 1024 || !['image/png','image/jpeg'].includes(f.type)))
                    throw Error('Cần từ 1 đến 5 ảnh PNG/JPEG, mỗi ảnh không quá 5 MB.');
                if (!await window.fixnearConfirm('Gửi yêu cầu thay đổi chuyên môn để quản trị viên xét duyệt?')) return;
                const upload = new FormData();
                body.serviceIds.forEach(id => upload.append('ServiceIds', id));
                if (body.experienceYears !== null) upload.append('ExperienceYears', body.experienceYears);
                if (body.introduction !== null) upload.append('Introduction', body.introduction);
                for (const file of evidence.files) upload.append('Evidence', file);
                const result = await request('api/partner-workflow/technicians/specializations', 'POST', upload);
                location.assign(form.dataset.root + 'Workflow?section=history&recordId=' + result.partnerRequestId);
                return;
            }
            const result = await request(path, method, body);
            show(result.message || 'Đã lưu thay đổi.');
            if (kind) form.reset();
            const link = document.createElement('a');
            link.href = form.dataset.back;
            link.className = 'btn btn-secondary-fixnear d-block mt-2';
            link.textContent = 'Về trang cá nhân';
            $('profileStatus').append(link);
        } catch (error) { show(error.message, true); }
        finally { button.disabled = false; }
    };
})();
