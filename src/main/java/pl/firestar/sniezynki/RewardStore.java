package pl.firestar.sniezynki;

import org.bukkit.entity.Player;

import java.util.List;

/** Zrodlo nagrod edytowane w RewardsGui (prezenty albo skrzynie). */
public interface RewardStore {
    String title();

    List<PresentTier.Reward> get();

    void save(List<PresentTier.Reward> list);

    void reset();

    void back(Player p);
}
