package com.klabis.groups.traininggroup.domain;

import org.springframework.util.Assert;

public record YearRange(int from, int to) {

    public YearRange {
        Assert.isTrue(from <= to, "from must not be after to");
    }
}
