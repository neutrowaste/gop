import 'package:flutter/material.dart';

import 'app.dart';
import 'config/api_config.dart';
import 'services/api_client.dart';
import 'services/armazenamento_sessao.dart';
import 'services/sessao_controller.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final sessao = SessaoController(armazenamento: ArmazenamentoSeguro());
  final api = ApiClient(
    baseUrl: apiBaseUrl,
    token: () => sessao.accessToken,
    onUnauthorized: sessao.encerrarPorExpiracao,
  );
  sessao.vincular(api);
  await sessao.restaurar();
  runApp(GopCampoApp(sessao: sessao, api: api));
}
