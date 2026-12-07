package com.openpis.playlist.repository;

import com.openpis.playlist.entity.PlaylistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PlaylistItemRepository extends JpaRepository<PlaylistItem, Long> {

    List<PlaylistItem> findByPlaylistIdOrderBySortOrderAsc(Long playlistId);

    List<PlaylistItem> findByPlaylistIdInOrderBySortOrderAsc(Collection<Long> playlistIds);

    boolean existsByMaterialId(Long materialId);

    @Query("SELECT pi.playlistId, COUNT(pi) FROM PlaylistItem pi WHERE pi.playlistId IN :ids GROUP BY pi.playlistId")
    List<Object[]> countByPlaylistIds(@Param("ids") Collection<Long> ids);

    @Modifying
    @Query("DELETE FROM PlaylistItem pi WHERE pi.playlistId = :playlistId")
    void deleteByPlaylistId(@Param("playlistId") Long playlistId);
}
