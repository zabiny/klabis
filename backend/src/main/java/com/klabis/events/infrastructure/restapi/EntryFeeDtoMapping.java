package com.klabis.events.infrastructure.restapi;

import com.klabis.common.domain.Money;

interface EntryFeeDtoMapping {

    default String toMoneyText(Money fee) {
        return fee == null ? null : fee.format();
    }
}
