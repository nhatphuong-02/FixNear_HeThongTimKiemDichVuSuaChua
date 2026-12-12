namespace FixNear.Domain.Enums;

public enum RequestState { 
    Draft = 1, 
    AwaitingRecipient = 2, 
    PendingAdmin = 3, 
    NeedsRevision = 4, 
    Completed = 5, 
    Rejected = 6, 
    Cancelled = 7 
}
