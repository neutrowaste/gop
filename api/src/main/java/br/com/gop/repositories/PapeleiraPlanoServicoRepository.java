package br.com.gop.repositories;

import br.com.gop.models.PapeleiraPlanoServico;
import br.com.gop.models.TipoServicoPapeleira;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface PapeleiraPlanoServicoRepository
	extends JpaRepository<PapeleiraPlanoServico, Long>, JpaSpecificationExecutor<PapeleiraPlanoServico> {

	Optional<PapeleiraPlanoServico> findByIdAndEmpresaId(Long id, Long empresaId);

	Optional<PapeleiraPlanoServico> findByEmpresaIdAndPapeleiraIdAndTipoServico(
		Long empresaId,
		Long papeleiraId,
		TipoServicoPapeleira tipoServico
	);
}
