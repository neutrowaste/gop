/// Base da API. No emulador Android, `10.0.2.2` é a máquina host.
/// Celular físico e o APK de campo recebem a URL por
/// `--dart-define=API_BASE_URL=https://dominio/api`.
const String apiBaseUrl = String.fromEnvironment(
  'API_BASE_URL',
  defaultValue: 'http://10.0.2.2:8080/api',
);

const String estiloMapa = 'https://tiles.openfreemap.org/styles/liberty';
