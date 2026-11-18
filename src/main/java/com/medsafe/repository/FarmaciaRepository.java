package com.medsafe.repository;

import com.medsafe.model.Farmacia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmaciaRepository extends JpaRepository<Farmacia, Long> {

    /** A preferida vem primeiro; as demais em ordem alfabetica. */
    List<Farmacia> findByUsuarioIdOrderByPreferidaDescNomeAsc(Long usuarioId);

    boolean existsByUsuarioId(Long usuarioId);

    Optional<Farmacia> findFirstByUsuarioIdOrderByIdAsc(Long usuarioId);

    /** Tira a marca de preferida das outras farmacias do usuario, antes de marcar uma nova (indice unico parcial). */
    @Modifying(flushAutomatically = true)
    @Query("update Farmacia f set f.preferida = false where f.usuario.id = :usuarioId and f.id <> :exceto and f.preferida = true")
    void desmarcarPreferidas(@Param("usuarioId") Long usuarioId, @Param("exceto") Long exceto);
}
