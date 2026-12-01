/// Decide a rota a partir da sessão. Função pura para o [GoRouter] e para teste.
String? redirecionarSessao({
  required bool autenticado,
  required bool bloquearPorPermissoes,
  required bool temOcorrencias,
  required String location,
}) {
  const login = '/login';
  const semAcesso = '/sem-acesso';
  const permissoes = '/permissoes';
  const home = '/modulos';

  if (!autenticado) {
    return location == login ? null : login;
  }
  if (bloquearPorPermissoes) {
    return location == permissoes ? null : permissoes;
  }
  if (!temOcorrencias) {
    return location == semAcesso ? null : semAcesso;
  }
  if (location == '/' || location == login || location == semAcesso || location == permissoes) {
    return home;
  }
  return null;
}
