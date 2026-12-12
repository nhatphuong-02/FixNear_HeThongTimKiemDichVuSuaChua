namespace FixNear.Web.ViewModels;

public sealed record AdminDashboardPage(
    int Users,
    int Shops,
    int Technicians,
    int Partners,
    int PendingRequests,
    int OpenComplaints,
    int PendingProposals,
    int Repairs);
