
using FixNear.Features.ServiceCatalog.Interfaces;
using FixNear.Features.ServiceCatalog.DTOs;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.RateLimiting;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Controllers
{
    public class ServiceWebController : Controller
    {
        public override void OnActionExecuting(Microsoft.AspNetCore.Mvc.Filters.ActionExecutingContext context)
        {
            if (User.IsInRole("4"))
            {
                context.Result = RedirectToAction("Index", "Dashboard", new { area = "Admin" });
                return;
            }
            if (User.IsInRole("3"))
            {
                context.Result = RedirectToAction("Specializations", "Profile");
                return;
            }
            base.OnActionExecuting(context);
        }

        private readonly IServiceCategoryService _categoryService;
        private readonly IServiceService _serviceService;

        public ServiceWebController(
            IServiceCategoryService categoryService,
            IServiceService serviceService)
        {
            _categoryService = categoryService;
            _serviceService = serviceService;
        }

        [HttpGet]
        public async Task<IActionResult> Index(string? keyword, int? categoryId, int page = 1)
        {
            keyword = keyword?.Trim();
            if (keyword?.Length > 100 || categoryId is <= 0 || page < 1) return BadRequest();
            var categories = await _categoryService.GetCategoriesAsync();
            var all = await _serviceService.GetServicesAsync();
            var filtered = all.Where(s => (!categoryId.HasValue || s.CategoryId == categoryId) &&
                (string.IsNullOrWhiteSpace(keyword) || s.ServiceName.Contains(keyword, StringComparison.CurrentCultureIgnoreCase) ||
                s.CategoryName.Contains(keyword, StringComparison.CurrentCultureIgnoreCase) || (s.Description?.Contains(keyword, StringComparison.CurrentCultureIgnoreCase) ?? false))).ToList();
            const int pageSize = 12;
            var pages = (int)Math.Ceiling(filtered.Count / (double)pageSize);
            page = Math.Min(page, Math.Max(1, pages));
            return View(new ServiceSearchViewModel(filtered.Skip((page-1)*pageSize).Take(pageSize).ToList(), categories, keyword, categoryId, page, pages, filtered.Count));
        }

        // Giữ liên kết cũ để không làm hỏng bookmark hoặc đường dẫn đã lưu.
        [HttpGet]
        public IActionResult Search()
        {
            return RedirectToAction(nameof(Diagnosis));
        }

        // Trang chẩn đoán theo mô tả triệu chứng, tách khỏi danh mục dịch vụ.
        [HttpGet]
        [ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
        public async Task<IActionResult> Diagnosis()
        {
            var categories = await _categoryService.GetCategoriesAsync();
            return View(new ServiceDiagnosisViewModel(categories));
        }

        // Tái sử dụng Service hiện tại; chỉ gửi mô tả tới AI khi được đồng ý.
        [HttpPost]
        [ValidateAntiForgeryToken]
        [EnableRateLimiting("service-suggestion")]
        [ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
        public async Task<IActionResult> Suggest(
            ServiceSuggestionRequestDto request,
            CancellationToken cancellationToken)
        {
            var categories = await _categoryService.GetCategoriesAsync();
            var model = new ServiceDiagnosisViewModel(categories)
            {
                Query = request.Query,
                CategoryId = request.CategoryId,
                UseAi = request.UseAi
            };

            if (!ModelState.IsValid)
            {
                return View("Diagnosis", model with
                {
                    ValidationMessage = "Nhập mô tả từ 2 đến 300 ký tự và danh mục hợp lệ."
                });
            }

            if (!request.UseAi)
            {
                return View("Diagnosis", model with
                {
                    ValidationMessage = "Vui lòng đồng ý sử dụng AI trước khi chẩn đoán."
                });
            }

            var result = await _serviceService.SuggestAsync(request, cancellationToken);
            return View("Diagnosis", model with { Result = result });
        }

        // Hiển thị danh sách dịch vụ theo danh mục
        [HttpGet]
        public async Task<IActionResult> Category(int id)
        {
            if (id <= 0)
            {
                return NotFound();
            }

            try
            {
                var category = await _categoryService
                    .GetCategoryByIdAsync(id);

                return View(category);
            }
            catch (KeyNotFoundException)
            {
                return NotFound();
            }
        }

        // Hiển thị chi tiết dịch vụ
        [HttpGet]
        public async Task<IActionResult> Detail(int id)
        {
            if (id <= 0)
            {
                return NotFound();
            }

            try
            {
                var service = await _serviceService
                    .GetServiceByIdAsync(id);

                return View(service);
            }
            catch (KeyNotFoundException)
            {
                return NotFound();
            }
        }
    }
}
