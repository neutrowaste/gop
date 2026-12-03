package br.com.gop.repositories;

import br.com.gop.models.Papeleira;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface PapeleiraRepository extends JpaRepository<Papeleira, Long>, JpaSpecificationExecutor<Papeleira> {

	Optional<Papeleira> findByIdAndEmpresaId(Long id, Long empresaId);

	List<Papeleira> findByEmpresaIdOrderByCodigoAsc(Long empresaId);

	List<Papeleira> findByEmpresaIdAndSetorIdAndAtivoTrueOrderByCodigoAsc(Long empresaId, Long setorId);

	boolean existsByEmpresaIdAndCodigoIgnoreCase(Long empresaId, String codigo);

	boolean existsByEmpresaIdAndCodigoIgnoreCaseAndIdNot(Long empresaId, String codigo, Long id);

	boolean existsByEmpresaIdAndQrCodeIgnoreCase(Long empresaId, String qrCode);

	boolean existsByEmpresaIdAndQrCodeIgnoreCaseAndIdNot(Long empresaId, String qrCode, Long id);

	Optional<Papeleira> findByEmpresaIdAndCodigoIgnoreCase(Long empresaId, String codigo);

	Optional<Papeleira> findByEmpresaIdAndQrCodeIgnoreCase(Long empresaId, String qrCode);
}
