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

@Getter
@Setter
@Entity
@Table(name = "checklist_item")
public class ChecklistItem extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "versao_id", nullable = false)
	private ChecklistVersao versao;

	@Column(nullable = false)
	private Integer ordem;

	@Column(nullable = false, length = 60)
	private String codigo;

	@Column(nullable = false, length = 220)
	private String titulo;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_resposta", nullable = false, length = 30)
	private TipoRespostaChecklist tipoResposta;

	@Column(nullable = false)
	private boolean obrigatorio = true;

	@Enumerated(EnumType.STRING)
	@Column(name = "exigencia_evidencia", nullable = false, length = 30)
	private ExigenciaEvidenciaChecklist exigenciaEvidencia = ExigenciaEvidenciaChecklist.NENHUMA;

	@Column(name = "gera_manutencao_se_nao_conforme", nullable = false)
	private boolean geraManutencaoSeNaoConforme = false;

	@Column(length = 300)
	private String ajuda;
}
