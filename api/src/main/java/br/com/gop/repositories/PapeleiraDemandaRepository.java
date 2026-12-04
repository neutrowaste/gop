package br.com.gop.repositories;

import br.com.gop.models.PapeleiraDemanda;
import br.com.gop.models.StatusDemandaPapeleira;
import br.com.gop.models.TipoServicoPapeleira;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PapeleiraDemandaRepository
	extends JpaRepository<PapeleiraDemanda, Long>, JpaSpecificationExecutor<PapeleiraDemanda> {

	Optional<PapeleiraDemanda> findByIdAndEmpresaId(Long id, Long empresaId);

	List<PapeleiraDemanda> findByEmpresaIdAndPlanejamentoIdOrderByPapeleiraCodigoAsc(Long empresaId, Long planejamentoId);

	Optional<PapeleiraDemanda> findByEmpresaIdAndChaveDeduplicacao(Long empresaId, String chaveDeduplicacao);

	boolean existsByEmpresaIdAndPapeleiraIdAndTipoServicoAndDataPrevistaAndStatusIn(
		Long empresaId,
		Long papeleiraId,
		TipoServicoPapeleira tipoServico,
		LocalDate dataPrevista,
		Collection<StatusDemandaPapeleira> statuses
	);
}
