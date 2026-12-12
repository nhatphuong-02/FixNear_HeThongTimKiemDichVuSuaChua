using System.Data;
using System.Security.Cryptography;
using FixNear.Domain.Models.Identity;
using FixNear.Domain.Models.Locations;
using FixNear.Domain.Models.Managers;
using FixNear.Domain.Models.Partners;
using FixNear.Domain.Models.Shops;
using FixNear.Domain.Models.Messaging;
using FixNear.Domain.Models.Notifications;
using FixNear.Domain.Enums;
using FixNear.Features.Auth.Interfaces;
using FixNear.Features.Partners.DTOs;
using FixNear.Infrastructure.Geocoding;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Partners.Exceptions;

public sealed class WorkflowException(string message, int status = 409) : Exception(message)
{
    public int Status { get; } = status;
}
