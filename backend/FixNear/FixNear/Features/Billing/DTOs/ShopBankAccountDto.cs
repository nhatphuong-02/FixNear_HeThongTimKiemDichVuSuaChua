using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Billing.DTOs;

public sealed class ShopBankAccountDto
{
    [Required, RegularExpression(@"^\d{6}$")]
    public string BankBin { get; set; } = "";

    [Required, RegularExpression(@"^\d{6,19}$")]
    public string BankAccountNo { get; set; } = "";

    [Required, MaxLength(100)]
    public string BankAccountName { get; set; } = "";
}
