package com.klabis.groups.traininggroup;

import com.klabis.groups.TrainingGroupId;

import com.klabis.common.tagging.TagSource;

public final class TrainingGroupTagSource {

    public static final String KIND = "TRAINING_GROUP";

    private TrainingGroupTagSource() {
    }

    public static TagSource of(TrainingGroupId id) {
        return new TagSource(KIND, id.uuid());
    }
}
