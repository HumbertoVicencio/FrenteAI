namespace DocuMaint.Application.Validators;

public static class ValidationConstants
{
    public static class Categoria
    {
        public const int NombreMin = 3;
        public const int NombreMax = 150;
        public const int DescripcionMax = 500;
    }

    public static class Equipo
    {
        public const int CodigoMin = 2;
        public const int CodigoMax = 50;
        public const int NombreMin = 3;
        public const int NombreMax = 200;
        public const int UbicacionMax = 300;
    }

    public static class Componente
    {
        public const int CodigoMin = 2;
        public const int CodigoMax = 50;
        public const int NombreMin = 3;
        public const int NombreMax = 200;
    }

    public static class Documento
    {
        public const int TituloMin = 5;
        public const int TituloMax = 300;
        public const int NotasValidacionMax = 1000;
        public const long TamanoMaxBytes = 50_000_000;
    }

    public static class Usuario
    {
        public const int EmailMax = 256;
        public const int NombreMin = 3;
        public const int NombreMax = 200;
        public const int PasswordMin = 8;
        public const int PasswordMax = 100;
    }

    public static class Empresa
    {
        public const int NombreMin = 3;
        public const int NombreMax = 200;
        public const int RutMax = 20;
    }

    public static class Faena
    {
        public const int NombreMin = 3;
        public const int NombreMax = 200;
        public const int UbicacionMax = 300;
    }
}
