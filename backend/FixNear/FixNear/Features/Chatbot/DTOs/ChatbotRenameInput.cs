using System.ComponentModel.DataAnnotations;
using FixNear.Features.ServiceCatalog.DTOs;
using FixNear.Features.Shops.DTOs;

namespace FixNear.Features.Chatbot.DTOs;

public class ChatbotRenameInput
{
    [Required, StringLength(100)]
    public string Title { get; set; } = string.Empty;
}
