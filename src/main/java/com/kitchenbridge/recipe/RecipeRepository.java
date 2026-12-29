package com.kitchenbridge.recipe;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {
    Optional<Recipe> findByIdAndOwnerIdAndDeletedAtIsNull(Long id, Long ownerId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Recipe r where r.id = :id and r.owner.id = :ownerId and r.deletedAt is null")
    Optional<Recipe> lockOwned(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Query(value = """
        select v from RecipeVersion v join fetch v.recipe r
        where v.versionNo = r.currentVersionNo
          and r.owner.id = :ownerId and r.deletedAt is null
          and lower(v.name) like lower(concat('%', :name, '%'))
          and lower(v.category) like lower(concat('%', :category, '%'))
          and (:ingredient = '' or exists (select i.id from Ingredient i
               where i.version = v and lower(i.name) like lower(concat('%', :ingredient, '%'))))
        order by r.id desc
        """, countQuery = """
        select count(v) from RecipeVersion v join v.recipe r
        where v.versionNo = r.currentVersionNo and r.owner.id = :ownerId and r.deletedAt is null
          and lower(v.name) like lower(concat('%', :name, '%'))
          and lower(v.category) like lower(concat('%', :category, '%'))
          and (:ingredient = '' or exists (select i.id from Ingredient i
               where i.version = v and lower(i.name) like lower(concat('%', :ingredient, '%'))))
        """)
    Page<RecipeVersion> search(@Param("ownerId") Long ownerId, @Param("name") String name,
                        @Param("ingredient") String ingredient, @Param("category") String category, Pageable pageable);
}
