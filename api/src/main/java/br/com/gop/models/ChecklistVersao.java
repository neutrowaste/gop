package br.com.gop.models;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Versão de um modelo de checklist (PAP-001 WEB-09).
 * Uma vez PUBLICADA, não pode ser alterada — qualquer revisão gera nova versão em RASCUNHO.
 */
@Getter
@Setter
@Entity
@Table(
	name = "checklist_versao",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_checklist_versao_modelo_numero", columnNames = {"modelo_id", "numero_versao"})
	}
)
public class ChecklistVersao extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "modelo_id", nullable = false)
	private ChecklistModelo modelo;

	@Column(name = "numero_versao", nullable = false)
	private Integer numeroVersao;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private StatusVersaoChecklist status = StatusVersaoChecklist.RASCUNHO;

	@Column(name = "vigencia_inicio")
	private LocalDate vigenciaInicio;

	@Column(name = "vigencia_fim")
	private LocalDate vigenciaFim;

	@Column(name = "publicada_em")
	private Instant publicadaEm;

	@Column(name = "publicada_por_usuario_id")
	private Long publicadaPorUsuarioId;

	@Column(length = 400)
	private String observacoes;

	@OneToMany(mappedBy = "versao", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("ordem ASC, id ASC")
	private List<ChecklistItem> itens = new ArrayList<>();
}
