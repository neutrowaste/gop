package br.com.gop.repositories;

import br.com.gop.models.PlanejamentoPapeleiraServico;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlanejamentoPapeleiraServicoRepository extends JpaRepository<PlanejamentoPapeleiraServico, Long> {

	List<PlanejamentoPapeleiraServico> findByEmpresaIdAndPlanejamentoIdOrderByIdAsc(Long empresaId, Long planejamentoId);
}
