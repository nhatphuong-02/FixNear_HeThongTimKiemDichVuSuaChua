(()=>{'use strict';const app=document.querySelector('#shops,#shopDetail');if(!app)return;const root=app.dataset.root,$=id=>document.getElementById(id),results=$('shopResults');const el=(tag,cls,text)=>{let x=document.createElement(tag);if(cls)x.className=cls;if(text!==undefined)x.textContent=text;return x;};const status=(text,error=false)=>{$('shopStatus').textContent=text;$('shopStatus').className=text?'alert mt-3 '+(error?'alert-danger':'alert-info'):'';};async function get(path, options = {}){const r=await fetch(root+path, options);const data=await r.json().catch(()=>({}));if(!r.ok)throw Error(data.message||'Không tải được dữ liệu ('+r.status+').');return data;}
function link(text,path){const a=el('a','btn btn-fixnear mt-auto',text);a.href=root+path;return a;}function card(parent,title){const col=el('div','col-12 col-md-6 col-lg-4'),box=el('article','fixnear-card shop-card');box.append(el('h3','',title));col.append(box);parent.append(col);return box;}function money(v){return new Intl.NumberFormat('vi-VN').format(v)+' đ';}
function image(url,alt){try{const u=new URL(url,location.href);if(u.protocol!=='https:'&&!(u.origin===location.origin&&u.protocol==='http:'))return null;const i=el('img','shop-image mb-3');i.src=u.href;i.alt=alt;i.loading='lazy';i.referrerPolicy='no-referrer';i.onerror=()=>i.remove();return i;}catch{return null;}}
function pager(container,page,pages,load){container.replaceChildren();if(pages<=1)return;const prev=el('button','btn btn-outline-fixnear','Trang trước'),next=el('button','btn btn-outline-fixnear','Trang sau');prev.disabled=page<=1;next.disabled=page>=pages;prev.onclick=()=>load(page-1);next.onclick=()=>load(page+1);container.append(prev,el('span','',`Trang ${page} / ${pages}`),next);}
if (app.id === 'shops') {
    const select = $('service');
    let last = null, revision = 0, locationRevision = 0;
    const ready = get('api/services').then(rows => {
        for (const row of rows) select.add(new Option(row.serviceName, row.serviceId));
        if (app.dataset.service) select.value = app.dataset.service;
    }).catch(e => status(e.message, true));
    function label(text) { $('locationLabel').textContent = text; }
    async function load(page) {
        if (!last) return;
        const ticket = ++revision;
        status('Đang tìm cửa hàng…');
        results.replaceChildren();
        $('shopPager').replaceChildren();
        try {
            const data = await get(last.path + '?' + new URLSearchParams({...last.query, page, pageSize:12}));
            if (ticket !== revision) return;
            for (const s of data.data || []) {
                const c = card(results, s.shopName);
                const cover = el('div', 'public-shop-cover');
                const logo = el('div', 'public-shop-logo');
                const img = s.logoUrl && image(s.logoUrl, 'Logo cửa hàng');
                if (img) logo.append(img);
                cover.append(logo);
                c.prepend(cover);
                // API media công khai chỉ trả ảnh của cửa hàng đủ điều kiện.
                get('api/shops/' + encodeURIComponent(s.shopId) + '/media').then(media => {
                    if (ticket !== revision || !c.isConnected) return;
                    const photos = media.images || [];
                    const primary = photos.find(p => p.isPrimary) || photos[0];
                    const photo = primary?.imageUrl && image(primary.imageUrl, 'Ảnh cửa hàng');
                    if (photo) cover.prepend(photo);
                    if (!logo.children.length && media.logoUrl) {
                        const logoImage = image(media.logoUrl, 'Logo cửa hàng');
                        if (logoImage) logo.append(logoImage);
                    }
                }).catch(() => { /* Không có ảnh: giữ vùng ảnh trống. */ });
                const rating = el('div', 'mb-3');
                rating.dataset.rating = s.ratingAverage ?? '';
                c.append(el('p', '', s.description || 'Thông tin đang cập nhật.'),
                    el('p', 'shop-address', s.address || ''),
                    el('p', 'shop-distance', `${Number(s.distanceKm).toFixed(2)} km`),
                    rating, link('Xem cửa hàng', 'ShopWeb/Detail/' + s.shopId));
            }
            status(data.total ? `Tìm thấy ${data.total} cửa hàng.` : 'Không có cửa hàng phù hợp trong bán kính đã chọn. Hãy thử mở rộng phạm vi.');
            pager($('shopPager'), page, data.totalPages || 0, load);
        } catch(e) { if (ticket === revision) status(e.message, true); }
    }
    function search() {
        const lat = $('lat').value, lon = $('lon').value;
        if (!lat || !lon || !$('lat').checkValidity() || !$('lon').checkValidity()) {
            status('Chọn vị trí của tôi hoặc địa chỉ mặc định trước khi tìm kiếm.', true);
            return;
        }
        last = {path:select.value ? 'api/services/' + encodeURIComponent(select.value) + '/shops' : 'api/shops/nearby',
            query:{latitude:lat, longitude:lon, radiusKm:$('radius').value, keyword:$('keyword').value}};
        load(1);
    }
    function setLocation(lat, lon, name) {
        $('lat').value = lat; $('lon').value = lon;
        label(name); search();
    }
    function geo() {
        const ticket = ++locationRevision;
        if (!navigator.geolocation) {
            label('Trình duyệt không hỗ trợ vị trí. Chọn địa chỉ hoặc nhập tọa độ khác.');
            return;
        }
        label('Đang lấy vị trí của bạn…');
        navigator.geolocation.getCurrentPosition(p => {
            if (ticket === locationRevision) setLocation(p.coords.latitude, p.coords.longitude, 'Đang dùng vị trí hiện tại của bạn.');
        }, () => {
            if (ticket !== locationRevision) return;
            label('Không lấy được vị trí. Chọn địa chỉ mặc định hoặc nhập tọa độ khác.');
            if (!$('lat').value) status('Cho phép truy cập vị trí để xem cửa hàng gần bạn.', true);
        }, {timeout:12000, maximumAge:60000});
    }
    async function useDefault(auto = false) {
        const ticket = ++locationRevision;
        try {
            const csrf = document.querySelector('#signedInTools [name=__RequestVerificationToken]')?.value;
            if (!csrf) throw Error('Phiên đăng nhập không còn hợp lệ.');
            const addresses = await get('api/customers/me/addresses', {headers:{'X-FixNear-CSRF':csrf},cache:'no-store'});
            if (ticket !== locationRevision) return;
            const address = addresses.find(a => a.isDefault && !a.isLocked);
            if (!address || address.latitude == null || address.longitude == null) {
                if (auto) { geo(); return; }
                label('Địa chỉ mặc định chưa có tọa độ. Cập nhật địa chỉ hoặc dùng vị trí hiện tại.');
                return;
            }
            setLocation(address.latitude, address.longitude, 'Địa chỉ mặc định: ' + [address.addressLine,address.wardName,address.provinceName].filter(Boolean).join(', '));
        } catch(e) { if (ticket === locationRevision) { if (auto) geo(); else status(e.message,true); } }
    }
    $('shopSearch').onsubmit = e => {e.preventDefault(); ++locationRevision; search();};
    $('geo').onclick = () => geo();
    if ($('defaultAddress')) $('defaultAddress').onclick = () => useDefault();
    for (const id of ['lat','lon']) $(id).addEventListener('input', () => {++locationRevision; label('Đang dùng tọa độ nhập thủ công.');});
    ready.then(() => { if (locationRevision) return; if (app.dataset.customer === 'true') useDefault(true); else geo(); });
}else{const id=encodeURIComponent(app.dataset.id);get('api/shops/'+id+'/public-profile').then(res=>{const s=res.data;$('shopName').textContent=s.shopName;const shopLogo=s.logoUrl&&image(s.logoUrl,'Logo cửa hàng');if(shopLogo){shopLogo.className='shop-detail-logo';$('shopInfo').append(shopLogo);}const a=s.address||{};$('shopInfo').append(el('p','',s.description||'Thông tin đang cập nhật.'),el('p','',[a.addressLine,a.wardName,a.provinceName].filter(Boolean).join(', ')),el('p','',[s.phone,s.email].filter(Boolean).join(' · ')),el('p','',s.isVerified?'Đã xác minh':'Chưa xác minh'));const score=el('div','mb-2');score.dataset.rating=s.ratingAverage??'';$('shopInfo').append(score);for(const photo of s.images||[]){const i=image(photo.imageUrl,photo.caption||s.shopName);if(i){const c=el('div','col-md-4');c.append(i);$('shopPhotos').append(c);}}}).catch(e=>status(e.message,true));let keyword='';async function load(page){results.replaceChildren();try{const data=await get('api/shops/'+id+'/public-services?'+new URLSearchParams({page,pageSize:12,keyword}));for(const s of data.data||[]){const c=card(results,s.serviceName);const p=s.currentPrice;let price='Liên hệ cửa hàng để biết giá';if(p){if(p.price!=null)price=money(p.price);else if(p.minPrice!=null&&p.maxPrice!=null)price=money(p.minPrice)+' – '+money(p.maxPrice);else if(p.minPrice!=null)price='Từ '+money(p.minPrice);else if(p.maxPrice!=null)price='Tối đa '+money(p.maxPrice);if(p.priceUnit)price+=' / '+p.priceUnit;}c.append(el('p','',s.shopDescription||s.serviceDescription||'Thông tin đang cập nhật.'),el('p','fw-bold',price),...(app.dataset.role==='1'||app.dataset.role==='0'?[link('Đặt lịch sửa chữa','Booking?'+new URLSearchParams({shopId:app.dataset.id,serviceId:s.serviceId}))]:[]));}if(!data.data?.length)results.append(el('p','shop-empty','Không tìm thấy dịch vụ.'));pager($('shopPager'),page,data.totalPages||0,load);}catch(e){status(e.message,true);}}
 $('publicServiceSearch').onsubmit=e=>{e.preventDefault();keyword=$('keyword').value;load(1);};load(1);
    async function reviews(page) {
        const node = $('shopReviews');
        node.replaceChildren();
        try {
            const res = await get('api/shops/' + id + '/reviews?' + new URLSearchParams({page,pageSize:10}));
            const rows = Array.isArray(res) ? res : Array.isArray(res.data) ? res.data : res.data?.reviews || res.data?.items || res.items || [];
            for (const r of rows) {
                const c = card(node, r.customerName || r.fullName || r.reviewerName || 'Khách hàng');
                const rating = el('div', 'mb-2');
                rating.dataset.rating = r.rating ?? '';
                c.append(rating);
                if (r.comment) c.append(el('p', 'review-comment', r.comment));
                if (r.createdAt) {
                    const d = new Date(/Z$|[+-]\d\d:\d\d$/.test(r.createdAt) ? r.createdAt : r.createdAt+'Z');
                    if (!isNaN(d)) c.append(el('p', 'small text-fixnear-brown', window.FixNearDisplay.dateTime(r.createdAt)));
                }
                for (const photo of r.images || []) {
                    const img = image(photo.imageUrl, 'Ảnh đánh giá');
                    if (img) c.append(img);
                }
                if (r.reply?.content) c.append(el('p', '', `Phản hồi: ${r.reply.content}`));
            }
            if (!rows.length) node.append(el('p', 'shop-empty', 'Chưa có đánh giá.'));
            pager($('reviewPager'), page, res.totalPages || res.data?.totalPages || Math.ceil((res.data?.totalCount || 0) / 10), reviews);
        } catch(e) { node.append(el('p', 'shop-empty', e.message)); }
    }
    reviews(1);
}

})();
