(() => {
    'use strict';

    const form = document.querySelector('#registerForm, #verifyForm');
    if (!form) return;
    const root = form.dataset.root;
    const msg = document.getElementById('authMessage');

    function status(text, error = true) {
        msg.textContent = text;
        msg.className = error ? 'alert alert-danger mt-3' : 'alert alert-success mt-3';
    }

    async function get(path) {
        const response = await fetch(root + path);
        if (!response.ok) throw Error('Không tải được dữ liệu.');
        return response.json();
    }

    async function post(action, data) {
        const response = await fetch(root + 'Account/' + action, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'X-FixNear-CSRF': form.querySelector('[name="__RequestVerificationToken"]').value
            },
            body: JSON.stringify(data)
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok) {
            throw Error([result.message, ...Object.values(result.errors || {}).flat()].filter(Boolean).join(' — ') || `Lỗi ${response.status}`);
        }
        return result;
    }

    function options(select, data, key, label, placeholder) {
        select.replaceChildren();
        if (placeholder) select.add(new Option(placeholder, ''));
        for (const row of data) select.add(new Option(row[label], row[key]));
    }

    if (form.id === 'registerForm') {
        const role = document.getElementById('role');
        const province = document.getElementById('province');
        const ward = document.getElementById('ward');
        const specialties = document.getElementById('specialties');
        const count = document.getElementById('specialtyCount');
        let specialtiesLoaded = false;

        function toggle(id, on) {
            const fieldset = document.getElementById(id);
            fieldset.hidden = !on;
            fieldset.disabled = !on;
        }

        function changeRole() {
            toggle('addressFields', role.value === 'Customer');
            toggle('shopFields', false);
            toggle('techFields', role.value === 'Technician');
        }

        function updateCount() {
            count.textContent = `Đã chọn ${specialties.querySelectorAll('input:checked').length} dịch vụ chuyên môn`;
        }

        // Mỗi dịch vụ có checkbox độc lập; nhấn cả dòng để chọn hoặc bỏ chọn.
        function renderSpecialties(rows) {
            specialties.replaceChildren();
            for (const row of rows) {
                const label = document.createElement('label');
                label.className = 'specialty-choice';
                const input = document.createElement('input');
                input.type = 'checkbox';
                input.name = 'serviceIds';
                input.value = row.serviceId;
                input.className = 'form-check-input';
                const text = document.createElement('span');
                text.textContent = row.serviceName;
                label.append(input, text);
                specialties.append(label);
            }
            if (!rows.length) specialties.textContent = 'Chưa có dịch vụ chuyên môn.';
            specialtiesLoaded = true;
            updateCount();
        }

        role.addEventListener('change', changeRole);
        specialties.addEventListener('change', updateCount);
        changeRole();
        get('api/locations/provinces')
            .then(rows => options(province, rows, 'provinceId', 'provinceName', 'Chọn tỉnh/thành'))
            .catch(error => status(error.message));
        province.addEventListener('change', async () => {
            options(ward, [], '', '', 'Chọn phường/xã');
            if (!province.value) return;
            const value = province.value;
            try {
                const rows = await get('api/locations/wards?provinceId=' + encodeURIComponent(value));
                if (province.value === value) options(ward, rows, 'wardId', 'wardName', 'Chọn phường/xã');
            } catch (error) { status(error.message); }
        });
        get('api/services').then(renderSpecialties).catch(error => {
            specialties.textContent = 'Không tải được danh sách chuyên môn. Hãy tải lại trang.';
            status(error.message);
        });

        form.addEventListener('submit', async event => {
            event.preventDefault();
            if (document.getElementById('confirm').value !== document.getElementById('password').value) {
                status('Mật khẩu nhập lại không khớp.');
                return;
            }
            if (role.value === 'Technician' && !specialtiesLoaded) {
                status('Chưa tải được danh sách chuyên môn.');
                return;
            }
            const data = {};
            for (const field of form.elements) {
                if (!field.name || field.matches(':disabled') || field.name.startsWith('__') || field.name === 'serviceIds') continue;
                if (field.value !== '') data[field.name] = field.dataset.type === 'number' ? Number(field.value) : field.value;
            }
            // Giữ hợp đồng API List<int> ServiceIds; không gửi chuyên môn của vai trò khác.
            if (role.value === 'Technician') {
                data.serviceIds = [...specialties.querySelectorAll('input:checked:not(:disabled)')].map(input => Number(input.value));
            }
            const button = form.querySelector('[type=submit]');
            button.disabled = true;
            try {
                await post('Register' + role.value, data);
                location.href = root + 'Account/Verify?email=' + encodeURIComponent(data.email);
            } catch (error) { status(error.message); }
            finally { button.disabled = false; }
        });
    } else {
        const email = document.getElementById('email');
        const otp = document.getElementById('otp');
        form.addEventListener('submit', async event => {
            event.preventDefault();
            const button = form.querySelector('button');
            button.disabled = true;
            try {
                await post('ConfirmEmail', { email: email.value, otp: otp.value });
                location.href = root + 'Account/Login';
            } catch (error) { status(error.message); }
            finally { button.disabled = false; }
        });
        document.getElementById('resend').addEventListener('click', async event => {
            if (!email.reportValidity()) return;
            const button = event.currentTarget;
            button.disabled = true;
            try {
                await post('Resend', { email: email.value });
                status('Đã gửi lại mã OTP.', false);
            } catch (error) { status(error.message); }
            finally { button.disabled = false; }
        });
    }
})();
