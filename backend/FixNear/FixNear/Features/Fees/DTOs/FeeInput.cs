using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Fees.DTOs;

public class FeeInput
{
    [Range(typeof(decimal),"0","10000000")]
    public decimal Amount { get; set; }
}
