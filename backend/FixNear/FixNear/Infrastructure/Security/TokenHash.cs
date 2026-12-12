using System.Security.Cryptography;
using System.Text;

namespace FixNear.Infrastructure.Security;

public static class TokenHash
{
    public static string Compute(string value) =>
        Convert.ToHexString(SHA256.HashData(Encoding.UTF8.GetBytes(value)));
}
