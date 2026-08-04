using System;
using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace DocuMaint.Infrastructure.Data.Migrations
{
    /// <inheritdoc />
    public partial class AddQnaQueryLog : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateTable(
                name: "QnaQueryLogs",
                columns: table => new
                {
                    Id = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    EmpresaId = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    FaenaId = table.Column<Guid>(type: "uniqueidentifier", nullable: true),
                    UsuarioId = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    EquipoId = table.Column<Guid>(type: "uniqueidentifier", nullable: true),
                    ComponenteId = table.Column<Guid>(type: "uniqueidentifier", nullable: true),
                    FueRespondida = table.Column<bool>(type: "bit", nullable: false),
                    FechaCreacion = table.Column<DateTime>(type: "datetime2", nullable: false),
                    FechaModificacion = table.Column<DateTime>(type: "datetime2", nullable: true),
                    UsuarioCreadorId = table.Column<Guid>(type: "uniqueidentifier", nullable: true),
                    UsuarioModificadorId = table.Column<Guid>(type: "uniqueidentifier", nullable: true),
                    Activo = table.Column<bool>(type: "bit", nullable: false, defaultValue: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_QnaQueryLogs", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "QnaQueryDocumentosCitados",
                columns: table => new
                {
                    Id = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    QnaQueryLogId = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    DocumentoId = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    DocumentoTitulo = table.Column<string>(type: "nvarchar(300)", maxLength: 300, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_QnaQueryDocumentosCitados", x => x.Id);
                    table.ForeignKey(
                        name: "FK_QnaQueryDocumentosCitados_QnaQueryLogs_QnaQueryLogId",
                        column: x => x.QnaQueryLogId,
                        principalTable: "QnaQueryLogs",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateIndex(
                name: "IX_Documentos_EmpresaId_Titulo",
                table: "Documentos",
                columns: new[] { "EmpresaId", "Titulo" },
                unique: true,
                filter: "[Activo] = 1");

            migrationBuilder.CreateIndex(
                name: "IX_QnaQueryDocumentosCitados_DocumentoId",
                table: "QnaQueryDocumentosCitados",
                column: "DocumentoId");

            migrationBuilder.CreateIndex(
                name: "IX_QnaQueryDocumentosCitados_QnaQueryLogId",
                table: "QnaQueryDocumentosCitados",
                column: "QnaQueryLogId");

            migrationBuilder.CreateIndex(
                name: "IX_QnaQueryLogs_EmpresaId_FaenaId_FechaCreacion",
                table: "QnaQueryLogs",
                columns: new[] { "EmpresaId", "FaenaId", "FechaCreacion" });
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropTable(
                name: "QnaQueryDocumentosCitados");

            migrationBuilder.DropTable(
                name: "QnaQueryLogs");

            migrationBuilder.DropIndex(
                name: "IX_Documentos_EmpresaId_Titulo",
                table: "Documentos");
        }
    }
}
