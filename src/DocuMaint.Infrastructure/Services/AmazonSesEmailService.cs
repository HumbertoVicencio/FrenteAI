using Amazon;
using Amazon.SimpleEmail;
using Amazon.SimpleEmail.Model;
using DocuMaint.Application.Interfaces;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Options;

namespace DocuMaint.Infrastructure.Services;

public class AmazonSesEmailService : IEmailService
{
    private readonly IAmazonSimpleEmailService _sesClient;
    private readonly SesOptions _options;
    private readonly ILogger<AmazonSesEmailService> _logger;

    public AmazonSesEmailService(
        IAmazonSimpleEmailService sesClient,
        IOptions<SesOptions> options,
        ILogger<AmazonSesEmailService> logger)
    {
        _sesClient = sesClient;
        _options = options.Value;
        _logger = logger;
    }

    public async Task SendEmailAsync(string to, string subject, string htmlBody, CancellationToken ct = default)
    {
        var request = new SendEmailRequest
        {
            Source = _options.SenderEmail,
            Destination = new Destination { ToAddresses = new List<string> { to } },
            Message = new Message
            {
                Subject = new Content(subject),
                Body = new Body { Html = new Content(htmlBody) }
            }
        };

        var response = await _sesClient.SendEmailAsync(request, ct);
        _logger.LogInformation("Email enviado vía SES a {To}: {Subject} (MessageId={MessageId})",
            to, subject, response.MessageId);
    }
}
