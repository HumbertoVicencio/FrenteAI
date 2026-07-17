using System.Net.Http.Headers;

namespace DocuMaint.Maui.Services;

public class TenantHttpHandler : DelegatingHandler
{
    protected override async Task<HttpResponseMessage> SendAsync(
        HttpRequestMessage request, CancellationToken ct)
    {
        var faenaId = Preferences.Default.Get("CurrentFaenaId", "");
        if (!string.IsNullOrEmpty(faenaId))
        {
            request.Headers.TryAddWithoutValidation("X-Faena-Id", faenaId);
        }

        return await base.SendAsync(request, ct);
    }
}
