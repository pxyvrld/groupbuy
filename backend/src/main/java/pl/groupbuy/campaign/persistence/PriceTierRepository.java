package pl.groupbuy.campaign.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Read access to price tiers outside the {@link Campaign} aggregate (search, D15). */
public interface PriceTierRepository extends Repository<PriceTier, UUID> {

    /** Tiers of all the given campaigns in one query (no N+1 for a page of search results). */
    @Query("SELECT t FROM PriceTier t WHERE t.campaign.id IN :campaignIds")
    List<PriceTier> findByCampaignIdIn(@Param("campaignIds") Collection<UUID> campaignIds);
}
