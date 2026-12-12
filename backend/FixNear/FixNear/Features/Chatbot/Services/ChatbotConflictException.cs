namespace FixNear.Features.Chatbot.Services;

public sealed class ChatbotConflictException(string message) : Exception(message) { }
