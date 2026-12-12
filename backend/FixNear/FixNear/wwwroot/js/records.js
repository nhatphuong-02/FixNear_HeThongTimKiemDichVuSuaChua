(() => { const method = document.getElementById('bookingMethod'), address = document.getElementById('bookingAddress'); if (method && address) {
    const select = address.querySelector('select');
    const sync = () => { address.hidden = method.value !== '1'; select.required = !address.hidden; select.disabled = address.hidden; const fee = document.getElementById("expectedTravelFee"), data = document.getElementById("bookingFees"); if (fee && data)
        fee.value = method.value === "1" ? data.dataset.travel : "0"; };
    method.addEventListener('change', sync);
    sync();
} })();
