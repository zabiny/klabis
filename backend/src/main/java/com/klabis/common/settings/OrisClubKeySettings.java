package com.klabis.common.settings;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

@SecondaryAdapter
@Component
class OrisClubKeySettings implements OrisClubKeyPort, OrisClubKeyAccessor {

    private final SystemSettings systemSettings;

    OrisClubKeySettings(SystemSettings systemSettings) {
        this.systemSettings = systemSettings;
    }

    @Override
    public void store(String clubKey) {
        Assert.hasText(clubKey, "Club key must not be blank");
        systemSettings.put(SettingKeys.ORIS_CLUB_KEY, clubKey);
    }

    @Override
    public boolean isSet() {
        return systemSettings.find(SettingKeys.ORIS_CLUB_KEY).isPresent();
    }

    @Override
    public void clear() {
        systemSettings.remove(SettingKeys.ORIS_CLUB_KEY);
    }

    @Override
    public String currentKey() {
        return systemSettings.find(SettingKeys.ORIS_CLUB_KEY).orElse(null);
    }
}
