package br.com.gop.repositories;

import br.com.gop.models.ChecklistModelo;
import br.com.gop.models.TipoServicoPapeleira;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChecklistModeloRepository extends JpaRepository<ChecklistModelo, Long> {

	Optional<ChecklistModelo> findByIdAndEmpresaId(Long id, Long empresaId);

	List<ChecklistModelo> findByEmpresaIdOrderByNomeAsc(Long empresaId);

	List<ChecklistModelo> findByEmpresaIdAndTipoServicoAndAtivoTrueOrderByNomeAsc(
		Long empresaId,
		TipoServicoPapeleira tipoServico
	);

	boolean existsByEmpresaIdAndCodigoIgnoreCase(Long empresaId, String codigo);

	boolean existsByEmpresaIdAndCodigoIgnoreCaseAndIdNot(Long empresaId, String codigo, Long id);
}
