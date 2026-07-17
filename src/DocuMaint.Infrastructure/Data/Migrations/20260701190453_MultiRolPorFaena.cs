using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace DocuMaint.Infrastructure.Data.Migrations
{
    /// <inheritdoc />
    public partial class MultiRolPorFaena : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropPrimaryKey(
                name: "PK_UsuariosFaenas",
                table: "UsuariosFaenas");

            migrationBuilder.AddPrimaryKey(
                name: "PK_UsuariosFaenas",
                table: "UsuariosFaenas",
                columns: new[] { "UsuarioId", "FaenaId", "Rol" });
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropPrimaryKey(
                name: "PK_UsuariosFaenas",
                table: "UsuariosFaenas");

            migrationBuilder.AddPrimaryKey(
                name: "PK_UsuariosFaenas",
                table: "UsuariosFaenas",
                columns: new[] { "UsuarioId", "FaenaId" });
        }
    }
}
