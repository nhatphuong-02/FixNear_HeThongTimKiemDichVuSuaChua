using FixNear.Features.Chatbot.Interfaces;
using FixNear.Features.Chatbot.Services;
using FixNear.Features.AccountSecurity.Interfaces;
using FixNear.Features.AccountSecurity.Services;
using FixNear.Features.Auth.Configurations;
using FixNear.Features.Auth.Interfaces;
using FixNear.Features.Auth.Services;
using FixNear.Features.Customers.Interfaces;
using FixNear.Features.Customers.Services;
using FixNear.Features.Invoices.Interfaces;
using FixNear.Features.Invoices.Services;
using FixNear.Features.Manager.Interfaces;
using FixNear.Features.Manager.Services;
using FixNear.Features.Payments.Interfaces;
using FixNear.Features.Payments.Services;
using FixNear.Features.Quotes.Interfaces;
using FixNear.Features.Quotes.Services;
using FixNear.Features.Repairs.Interfaces;
using FixNear.Features.Repairs.Services;
using FixNear.Features.Reviews.Interfaces;
using FixNear.Features.Reviews.Services;
using FixNear.Features.ServiceCatalog.Interfaces;
using FixNear.Features.ServiceCatalog.Services;
using FixNear.Features.Shops.Interfaces;
using FixNear.Features.Shops.Services;
using FixNear.Features.Technicians.Interfaces;
using FixNear.Features.Technicians.Services;
using FixNear.Features.Warranties.Interfaces;
using FixNear.Features.Warranties.Services;
using FixNear.Infrastructure.Persistence;
using FixNear.Infrastructure.AI;
using FixNear.Infrastructure.Configurations;
using FixNear.Infrastructure.Security;
using Microsoft.EntityFrameworkCore;
using FixNear.Infrastructure.Geocoding;

namespace FixNear.Infrastructure.DependencyInjection;

public static class ServicesRegistration
{
    public static IServiceCollection AddFixNearServices(
        this IServiceCollection services,
        IConfiguration configuration)
    {
        // Database
        services.AddDbContext<FixNearDbContext>(options =>
            options.UseSqlServer(configuration.GetConnectionString("DefaultConnection")));

        //AccountSecurity
        services.AddScoped<IAccountSecurityService, AccountSecurityService>();

        // Authentication
        services.AddScoped<IJwtService, JwtService>();
        services.AddScoped<IAuthService, AuthService>();
        services.AddScoped<IEmailService, EmailService>();
        services.Configure<EmailSettings>(configuration.GetSection("EmailSettings"));

        // Customer & Manager
        services.AddScoped<ICustomerService, CustomerService>();
        services.AddScoped<IManagerService, ManagerService>();

        // Service Catalog
        services.AddScoped<IServiceCategoryService, ServiceCategoryService>();
        services.AddScoped<IServiceService, ServiceService>();
        services.Configure<AiSuggestionSettings>(configuration.GetSection("AiSuggestion"));
        // Gemini có thể cần thêm thời gian để phân tích triệu chứng.
        services.AddHttpClient<GeminiClient>(client =>
        {
            client.Timeout = TimeSpan.FromSeconds(30);
        });

        services.AddScoped<ServiceSuggestionAiClient>();
        services.AddScoped<IChatbotService, ChatbotService>();
        services.AddScoped<IChatbotLookupService, ChatbotLookupService>();

        //Shop
        services.AddScoped<IShopService, ShopService>();

        // Repair Request
        services.AddScoped<IRepairItemService, RepairItemService>();
        services.AddScoped<IRepairScheduleService, RepairScheduleService>();
        services.AddScoped<IWarrantyService, WarrantyService>();

        // Technician
        services.AddScoped<ITechnicianService, TechnicianService>();
        services.AddScoped<ITechnicianAssignmentService, TechnicianAssignmentService>();
        services.AddScoped<ITechnicianRepairService, TechnicianRepairService>();



        // Quote
        services.AddScoped<IQuoteService, QuoteService>();

        // Invoice & Payment
        services.AddScoped<IInvoiceService, InvoiceService>();
        services.AddScoped<IPaymentService, PaymentService>();

        // Review
        services.AddScoped<IReviewService, ReviewService>();

        // Geocoding
        services.AddHttpClient<IGeocodingService, LocationIqGeocodingService>(
            client =>
            {
                client.Timeout = TimeSpan.FromSeconds(5);
            });
        services.AddScoped<IAddressLocationService, AddressLocationService>();

        return services;
    }
}
