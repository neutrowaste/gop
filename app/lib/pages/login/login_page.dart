import 'package:flutter/material.dart';

import '../../components/alerta_mensagem.dart';
import '../../components/chrome_gop.dart';
import '../../services/sessao_controller.dart';
import '../../theme/gop_theme.dart';

class LoginPage extends StatefulWidget {
  const LoginPage({super.key, required this.sessao});

  final SessaoController sessao;

  @override
  State<LoginPage> createState() => _LoginPageState();
}

class _LoginPageState extends State<LoginPage> {
  final _form = GlobalKey<FormState>();
  final _email = TextEditingController();
  final _senha = TextEditingController();
  var _enviando = false;
  var _ocultarSenha = true;
  String? _erro;
  String? _aviso;

  @override
  void initState() {
    super.initState();
    _aviso = widget.sessao.aviso;
    widget.sessao.consumirAviso();
  }

  @override
  void dispose() {
    _email.dispose();
    _senha.dispose();
    super.dispose();
  }

  Future<void> _enviar() async {
    setState(() => _erro = null);
    if (!(_form.currentState?.validate() ?? false)) return;
    setState(() => _enviando = true);
    final erro = await widget.sessao.entrar(_email.text, _senha.text);
    if (!mounted) return;
    setState(() {
      _enviando = false;
      _erro = erro;
    });
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: DecoratedBox(
        decoration: const BoxDecoration(
          color: slate50,
          gradient: RadialGradient(
            center: Alignment(0, -1.1),
            radius: 1.15,
            colors: [Color(0x140B1F3A), slate50],
          ),
        ),
        child: SafeArea(
          child: Center(
            child: SingleChildScrollView(
              padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 32),
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 420),
                child: Column(
                  children: [
                    const MarcaGop(tamanho: 48),
                    const SizedBox(height: 16),
                    const Text(
                      'GERENCIAMENTO OPERACIONAL',
                      textAlign: TextAlign.center,
                      style: TextStyle(
                        color: navy600,
                        fontSize: 11,
                        fontWeight: FontWeight.w600,
                        letterSpacing: 2.4,
                      ),
                    ),
                    const SizedBox(height: 10),
                    const Text(
                      'GOP',
                      style: TextStyle(
                        color: slate900,
                        fontSize: 30,
                        fontWeight: FontWeight.w600,
                        letterSpacing: -0.4,
                      ),
                    ),
                    const SizedBox(height: 6),
                    const SizedBox(height: 28),
                    CartaoGop(
                      padding: const EdgeInsets.all(20),
                      child: Form(
                        key: _form,
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            if (_aviso != null) ...[
                              _avisoSessao(_aviso!),
                              const SizedBox(height: 16),
                            ],
                            const Text(
                              'Email',
                              style: TextStyle(fontSize: 14, fontWeight: FontWeight.w500, color: slate700),
                            ),
                            const SizedBox(height: 6),
                            TextFormField(
                              controller: _email,
                              keyboardType: TextInputType.emailAddress,
                              autofillHints: const [AutofillHints.username],
                              textInputAction: TextInputAction.next,
                              decoration: const InputDecoration(hintText: 'admin@gop.com'),
                              validator: (valor) {
                                final texto = valor?.trim() ?? '';
                                if (texto.isEmpty || !texto.contains('@')) return 'Informe um email válido.';
                                return null;
                              },
                            ),
                            const SizedBox(height: 16),
                            const Text(
                              'Senha',
                              style: TextStyle(fontSize: 14, fontWeight: FontWeight.w500, color: slate700),
                            ),
                            const SizedBox(height: 6),
                            TextFormField(
                              controller: _senha,
                              obscureText: _ocultarSenha,
                              autofillHints: const [AutofillHints.password],
                              textInputAction: TextInputAction.done,
                              onFieldSubmitted: (_) => _enviar(),
                              decoration: InputDecoration(
                                hintText: '••••••••',
                                suffixIcon: IconButton(
                                  onPressed: () => setState(() => _ocultarSenha = !_ocultarSenha),
                                  icon: Icon(
                                    _ocultarSenha ? Icons.visibility_outlined : Icons.visibility_off_outlined,
                                    color: slate400,
                                  ),
                                ),
                              ),
                              validator: (valor) {
                                if ((valor ?? '').length < 6) return 'Informe a senha (mínimo 6 caracteres).';
                                return null;
                              },
                            ),
                            if (_erro != null) ...[
                              const SizedBox(height: 16),
                              AlertaMensagem.erro(_erro!),
                            ],
                            const SizedBox(height: 20),
                            FilledButton.icon(
                              onPressed: _enviando ? null : _enviar,
                              icon: const Icon(Icons.login, size: 18),
                              label: Text(_enviando ? 'Entrando…' : 'Entrar'),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _avisoSessao(String texto) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
      decoration: BoxDecoration(
        color: amber50,
        borderRadius: raioControle,
        border: Border.all(color: amber200),
      ),
      child: Text(texto, style: const TextStyle(color: amber800, fontSize: 14, height: 1.35)),
    );
  }
}
