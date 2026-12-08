package com.cyberguard.repository;

import com.cyberguard.model.MitreTechnique;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface MitreTechniqueRepository extends JpaRepository<MitreTechnique, String> {

    @Query("SELECT DISTINCT t FROM MitreTechnique t JOIN t.tacticIds tid WHERE tid = :tacticId ORDER BY t.id")
    List<MitreTechnique> findByTactic(@Param("tacticId") String tacticId);

    @Query("""
        SELECT t FROM MitreTechnique t
        WHERE LOWER(t.id) LIKE LOWER(CONCAT('%', :q, '%'))
           OR LOWER(t.name) LIKE LOWER(CONCAT('%', :q, '%'))
           OR LOWER(t.description) LIKE LOWER(CONCAT('%', :q, '%'))
        ORDER BY t.id
        """)
    List<MitreTechnique> search(@Param("q") String q);
}
