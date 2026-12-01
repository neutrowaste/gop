import 'package:url_launcher/url_launcher.dart';

Future<bool> abrirNoMapa(double latitude, double longitude) async {
  final geo = Uri.parse('geo:$latitude,$longitude?q=$latitude,$longitude');
  try {
    if (await launchUrl(geo, mode: LaunchMode.externalApplication)) {
      return true;
    }
  } catch (_) {}
  final web = Uri.https('www.google.com', '/maps/search/', {
    'api': '1',
    'query': '$latitude,$longitude',
  });
  return launchUrl(web, mode: LaunchMode.externalApplication);
}
