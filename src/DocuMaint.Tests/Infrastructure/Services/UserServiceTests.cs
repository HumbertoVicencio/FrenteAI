using DocuMaint.Application.Interfaces;
using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Enums;
using DocuMaint.Domain.Interfaces;
using DocuMaint.Infrastructure.Auth;
using DocuMaint.Infrastructure.Data;
using DocuMaint.Infrastructure.Services;
using FluentAssertions;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Logging;
using Moq;

namespace DocuMaint.Tests.Infrastructure.Services;

public class UserServiceTests
{
    private readonly AppDbContext _dbContext;
    private readonly Mock<IEmailService> _emailMock;
    private readonly Mock<ILogger<UserService>> _loggerMock;
    private readonly UserService _service;

    public UserServiceTests()
    {
        var options = new DbContextOptionsBuilder<AppDbContext>()
            .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
            .Options;
            
        var tenantMock = new Mock<ITenantProvider>();
        tenantMock.Setup(t => t.EmpresaActualId).Returns(Guid.NewGuid());
        tenantMock.Setup(t => t.FaenaActualId).Returns(Guid.NewGuid());

        _dbContext = new AppDbContext(options, tenantMock.Object);
        _emailMock = new Mock<IEmailService>();
        _loggerMock = new Mock<ILogger<UserService>>();
        
        _service = new UserService(_dbContext, _emailMock.Object, _loggerMock.Object);
    }

    [Fact]
    public async Task ValidarCredencialesAsync_ShouldReturnTrue_WhenCredentialsAreValid()
    {
        // Arrange
        var password = "MySecretPassword123!";
        var hash = PasswordHasher.Hash(password);
        
        var user = new User("test@example.com", "Test User", hash, UserRole.SysAdmin, Guid.NewGuid(), Guid.NewGuid(), false);
        _dbContext.Usuarios.Add(user);
        await _dbContext.SaveChangesAsync();

        // Act
        var result = await _service.ValidarCredencialesAsync("test@example.com", password);

        // Assert
        result.Should().BeTrue();
    }

    [Fact]
    public async Task ValidarCredencialesAsync_ShouldReturnFalse_WhenEmailIsWrong()
    {
        // Arrange
        var password = "MySecretPassword123!";
        var hash = PasswordHasher.Hash(password);
        
        var user = new User("test@example.com", "Test User", hash, UserRole.SysAdmin, Guid.NewGuid(), Guid.NewGuid(), false);
        _dbContext.Usuarios.Add(user);
        await _dbContext.SaveChangesAsync();

        // Act
        var result = await _service.ValidarCredencialesAsync("wrong@example.com", password);

        // Assert
        result.Should().BeFalse();
    }

    [Fact]
    public async Task ValidarCredencialesAsync_ShouldReturnFalse_WhenPasswordIsWrong()
    {
        // Arrange
        var password = "MySecretPassword123!";
        var wrongPassword = "WrongPassword!";
        var hash = PasswordHasher.Hash(password);
        
        var user = new User("test@example.com", "Test User", hash, UserRole.SysAdmin, Guid.NewGuid(), Guid.NewGuid(), false);
        _dbContext.Usuarios.Add(user);
        await _dbContext.SaveChangesAsync();

        // Act
        var result = await _service.ValidarCredencialesAsync("test@example.com", wrongPassword);

        // Assert
        result.Should().BeFalse();
    }
}
