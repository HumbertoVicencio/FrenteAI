using DocuMaint.Infrastructure.Auth;
using FluentAssertions;

namespace DocuMaint.Tests.Infrastructure.Auth;

public class PasswordHasherTests
{
    [Fact]
    public void Hash_ShouldReturnDifferentHashes_ForSamePassword_DueToSalt()
    {
        // Arrange
        var password = "TestPassword123!";

        // Act
        var hash1 = PasswordHasher.Hash(password);
        var hash2 = PasswordHasher.Hash(password);

        // Assert
        hash1.Should().NotBeNullOrWhiteSpace();
        hash2.Should().NotBeNullOrWhiteSpace();
        hash1.Should().NotBe(hash2);
    }

    [Fact]
    public void Verify_ShouldReturnTrue_ForCorrectPassword()
    {
        // Arrange
        var password = "SecurePassword456$";
        var hash = PasswordHasher.Hash(password);

        // Act
        var result = PasswordHasher.Verify(password, hash);

        // Assert
        result.Should().BeTrue();
    }

    [Fact]
    public void Verify_ShouldReturnFalse_ForIncorrectPassword()
    {
        // Arrange
        var password = "SecurePassword456$";
        var wrongPassword = "WrongPassword!";
        var hash = PasswordHasher.Hash(password);

        // Act
        var result = PasswordHasher.Verify(wrongPassword, hash);

        // Assert
        result.Should().BeFalse();
    }
}
