package br.com.gop.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Point;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Lixeira pública fixa georreferenciada (PAP-001).
 * Unidade espacial auditável do módulo Papeleiras (Point SRID 4326),
 * sem vínculo obrigatório com rastreador GPS LUT-0000.
 */
@Getter
@Setter
@Entity
@Table(
	name = "papeleira",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_papeleira_empresa_codigo", columnNames = {"empresa_id", "codigo"}),
		@UniqueConstraint(name = "uk_papeleira_empresa_qr_code", columnNames = {"empresa_id", "qr_code"})
	},
	indexes = {
		@Index(name = "idx_papeleira_empresa_setor", columnList = "empresa_id,setor_id"),
		@Index(name = "idx_papeleira_empresa_ativo", columnList = "empresa_id,ativo"),
		@Index(name = "idx_papeleira_empresa_contrato", columnList = "empresa_id,codigo_contrato")
	}
)
public class Papeleira extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "setor_id", nullable = false)
	private Setor setor;

	/** Código operacional único por empresa (ex.: PAP-0700). */
	@Column(nullable = false, length = 80)
	private String codigo;

	/** Conteúdo do QR Code fixado na papeleira; opcional no pré-cadastro, único por empresa quando informado. */
	@Column(name = "qr_code", length = 160)
	private String qrCode;

	@JdbcTypeCode(SqlTypes.GEOMETRY)
	@Column(nullable = false, columnDefinition = "geometry(Point,4326)")
	private Point geom;

	@Column(length = 255)
	private String endereco;

	@Column(length = 120)
	private String bairro;

	@Column(length = 60)
	private String lote;

	@Column(length = 60)
	private String rpa;

	@Column(name = "codigo_contrato", length = 80)
	private String codigoContrato;

	@Column(name = "data_instalacao")
	private LocalDate dataInstalacao;

	@Enumerated(EnumType.STRING)
	@Column(name = "condicao_fisica", nullable = false, length = 30)
	private CondicaoFisicaPapeleira condicaoFisica = CondicaoFisicaPapeleira.NAO_AVALIADA;

	@Column(length = 500)
	private String observacoes;

	@Column(nullable = false)
	private boolean ativo = true;

	@Column(name = "motivo_inativacao", length = 300)
	private String motivoInativacao;

	@Column(name = "inativada_em")
	private Instant inativadaEm;
}
