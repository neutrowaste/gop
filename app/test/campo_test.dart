import 'package:flutter_test/flutter_test.dart';
import 'package:gop_campo/formatacao.dart';
import 'package:gop_campo/guards/auth_guard.dart';
import 'package:gop_campo/models/local_campo.dart';
import 'package:gop_campo/models/mapa_ativo.dart';
import 'package:gop_campo/models/ocorrencia.dart';
import 'package:gop_campo/models/sessao.dart';
import 'package:gop_campo/services/api_erro.dart';

void main() {
  test('data local usa o dia civil do aparelho', () {
    expect(dataIsoLocal(DateTime(2026, 11, 25, 23, 40)), '2026-11-25');
    expect(formatarDataIso('2026-11-25'), '25/11/2026');
  });

  test('ocorrência de GPS em silêncio não exige trecho', () {
    final ocorrencia = Ocorrencia.fromJson({
      'id': 9,
      'escalaId': 3,
      'escalaData': '2026-11-25',
      'setorNome': 'Centro',
      'colaboradoresNomes': 'Ana',
      'equipamentoId': 12,
      'equipamentoCodigo': 'LUT-0001',
      'trechoExecucaoId': null,
      'trechoCodigo': null,
      'tipo': 'GPS_SILENCIOSO',
      'descricao': 'Ativo GPS LUT-0001 sem transmissão há 60 minutos',
      'status': 'ABERTA',
      'detectadaEm': '2026-11-25T15:00:00Z',
      'resolvidaEm': null,
      'resolvidaPorNome': null,
      'observacaoResolucao': null,
      'temEvidenciaFoto': true,
      'ativo': true,
    });

    expect(ocorrencia.gpsSilencioso, isTrue);
    expect(ocorrencia.temEvidenciaFoto, isTrue);
    expect(ocorrencia.trechoCodigo, isNull);
    expect(ocorrencia.aberta, isTrue);
  });

  test('GPS em silêncio fica no topo da lista', () {
    final ordem = _ocorrencia(1, tipoOrdemPlanoViolada);
    final gps = _ocorrencia(2, tipoGpsSilencioso);
    final lista = destacarGpsSilencioso([ordem, gps]);
    expect(lista.map((item) => item.id), [2, 1]);
  });

  test('última posição casa escala e equipamento', () {
    final ativo = ativoDaOcorrencia(
      escalaId: 3,
      equipamentoId: 12,
      ativos: [
        _ativo(escalaId: 3, equipamentoId: 9),
        _ativo(escalaId: 3, equipamentoId: 12),
      ],
    );
    expect(ativo?.equipamentoCodigo, 'LUT-0012');
  });

  test('problema da API usa o campo detail', () {
    expect(
      mensagemHttp(422, '{"detail":"Ocorrência já foi tratada"}', 'Falha'),
      'Ocorrência já foi tratada',
    );
    expect(mensagemHttp(401, '', 'Falha'), 'Email ou senha inválidos');
  });

  test('sessão vencida não permanece vigente', () {
    final sessao = Sessao(
      accessToken: 'token',
      tokenType: 'Bearer',
      expiraEm: DateTime.now().toUtc().subtract(const Duration(minutes: 1)),
      usuarioId: 1,
      empresaId: 2,
      empresaNome: 'Empresa',
      empresaCodigo: 'EMP',
      nome: 'Gestor',
      email: 'gestor@gop.local',
      papeis: const ['ADMIN_EMPRESA'],
      permissoes: const [],
    );
    expect(sessao.vigente, isFalse);
    expect(sessao.ehAdminEmpresa, isTrue);
  });

  test('local de campo lê o trecho em latitude e longitude e ignora o restante', () {
    final local = LocalCampo.fromJson({
      'trechoDestaqueId': 500,
      'ativo': {
        'escalaId': 3,
        'equipamentoId': 12,
        'equipamentoCodigo': 'LUT-0012',
        'colaboradoresNomes': 'Ana',
        'setorNome': 'Centro',
        'turno': 'MANHA',
        'supervisorNome': 'Paulo',
        'latitude': -23.55,
        'longitude': -46.63,
        'velocidadeKmh': 12,
        'recebidoEm': '2026-11-25T14:00:00Z',
        'situacaoSinal': 'ONLINE',
      },
      'trechos': [
        {
          'trechoExecucaoId': 500,
          'escalaId': 3,
          'trechoCodigo': 'T-01',
          'ruaNome': 'Rua A',
          'ordem': 1,
          'status': 'PENDENTE',
          'percentualExecutado': 10,
          'geometry': {
            'type': 'LineString',
            'coordinates': [
              [-46.63, -23.55],
              [-46.64, -23.56],
            ],
          },
        },
      ],
    });

    expect(local.trechoDestaque?.ruaNome, 'Rua A');
    expect(local.trechoDestaque?.pontos.first.latitude, -23.55);
    expect(local.trechoDestaque?.pontos.first.longitude, -46.63);
    expect(destinoDoLocal(local)?.latitude, -23.55);
    expect(local.trechos, hasLength(1));
  });

  test('sem posição do ativo, o destino é o meio do trecho da ocorrência', () {
    final local = LocalCampo(
      trechoDestaqueId: 7,
      ativo: null,
      trechos: [
        MapaTrecho(
          trechoExecucaoId: 7,
          escalaId: 1,
          trechoCodigo: 'T-02',
          ruaNome: 'Rua B',
          ordem: 2,
          status: 'PENDENTE',
          percentualExecutado: 0,
          pontos: const [
            PontoMapa(latitude: -23.1, longitude: -46.1),
            PontoMapa(latitude: -23.2, longitude: -46.2),
            PontoMapa(latitude: -23.3, longitude: -46.3),
          ],
        ),
      ],
    );
    expect(destinoDoLocal(local)?.latitude, -23.2);
  });

  test('guarda manda para login, módulos ou sem acesso', () {
    expect(
      redirecionarSessao(
        autenticado: false,
        bloquearPorPermissoes: false,
        temOcorrencias: false,
        location: '/ocorrencias',
      ),
      '/login',
    );
    expect(
      redirecionarSessao(
        autenticado: true,
        bloquearPorPermissoes: false,
        temOcorrencias: true,
        location: '/login',
      ),
      '/modulos',
    );
    expect(
      redirecionarSessao(
        autenticado: true,
        bloquearPorPermissoes: false,
        temOcorrencias: true,
        location: '/modulos',
      ),
      isNull,
    );
    expect(
      redirecionarSessao(
        autenticado: true,
        bloquearPorPermissoes: false,
        temOcorrencias: true,
        location: '/papeleiras',
      ),
      isNull,
    );
    expect(
      redirecionarSessao(
        autenticado: true,
        bloquearPorPermissoes: false,
        temOcorrencias: false,
        location: '/ocorrencias',
      ),
      '/sem-acesso',
    );
    expect(
      redirecionarSessao(
        autenticado: true,
        bloquearPorPermissoes: true,
        temOcorrencias: false,
        location: '/ocorrencias',
      ),
      '/permissoes',
    );
    expect(
      redirecionarSessao(
        autenticado: true,
        bloquearPorPermissoes: false,
        temOcorrencias: true,
        location: '/ocorrencias/9',
      ),
      isNull,
    );
  });
}

Ocorrencia _ocorrencia(int id, String tipo) {
  return Ocorrencia(
    id: id,
    escalaId: 1,
    escalaData: '2026-11-25',
    setorNome: 'Centro',
    colaboradoresNomes: 'Ana',
    equipamentoId: 1,
    equipamentoCodigo: 'LUT-0001',
    trechoExecucaoId: null,
    trechoCodigo: null,
    tipo: tipo,
    descricao: 'descricao',
    status: statusAberta,
    detectadaEm: '2026-11-25T15:00:00Z',
    resolvidaEm: null,
    resolvidaPorNome: null,
    observacaoResolucao: null,
    temEvidenciaFoto: false,
    ativo: true,
  );
}

MapaAtivo _ativo({required int escalaId, required int equipamentoId}) {
  return MapaAtivo(
    escalaId: escalaId,
    equipamentoId: equipamentoId,
    equipamentoCodigo: 'LUT-${equipamentoId.toString().padLeft(4, '0')}',
    colaboradoresNomes: 'Ana',
    setorNome: 'Centro',
    turno: 'MANHA',
    supervisorNome: 'Paulo',
    latitude: -23.5,
    longitude: -46.6,
    velocidadeKmh: 0,
    recebidoEm: '2026-11-25T14:00:00Z',
    situacaoSinal: sinalOffline,
  );
}
