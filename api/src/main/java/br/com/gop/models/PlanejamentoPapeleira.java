package br.com.gop.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Planejamento operacional de Papeleiras (WEB-11 / WEB-13 / WEB-14).
 * Agrupa a programação de um setor/serviço para execução por supervisores via celular/GPS
 * (sem Lutocar), vinculando opcionalmente uma Escala do módulo COLETA_PAPELEIRAS e uma
 * versão PUBLICADA de checklist.
 */
@Getter
@Setter
@Entity
@Table(name = "planejamento_papeleira")
public class PlanejamentoPapeleira extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@Column(nullable = false, length = 160)
	private String titulo;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "setor_id", nullable = false)
	private Setor setor;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "escala_id")
	private Escala escala;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_servico", nullable = false, length = 30)
	private TipoServicoPapeleira tipoServico = TipoServicoPapeleira.HIGIENIZACAO;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "checklist_versao_id", nullable = false)
	private ChecklistVersao checklistVersao;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "supervisor_usuario_id", nullable = false)
	private Usuario supervisor;

	@Column(name = "data_prevista", nullable = false)
	private LocalDate dataPrevista;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Turno turno = Turno.MANHA;

	@Column(name = "lote_referencia", length = 60)
	private String loteReferencia;

	@Column(columnDefinition = "TEXT")
	private String observacoes;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private StatusPlanejamentoPapeleira status = StatusPlanejamentoPapeleira.RASCUNHO;

	@Column(name = "publicado_em")
	private Instant publicadoEm;

	@Column(name = "publicado_por_usuario_id")
	private Long publicadoPorUsuarioId;

	@Column(name = "motivo_cancelamento", columnDefinition = "TEXT")
	private String motivoCancelamento;

	@Column(name = "cancelado_em")
	private Instant canceladoEm;

	@Column(nullable = false)
	private boolean ativo = true;
}
