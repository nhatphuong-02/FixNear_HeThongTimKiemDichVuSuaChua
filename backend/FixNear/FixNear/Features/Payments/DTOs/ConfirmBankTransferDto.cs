using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Payments.DTOs;

public sealed class ConfirmBankTransferDto
{
    [Required, MinLength(5), MaxLength(100)]
    public string BankTransactionCode { get; set; } = "";
}
