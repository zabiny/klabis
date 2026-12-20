package com.klabis.events.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Capacity and substitutes")
class CapacityTest {

    @Test
    @DisplayName("unlimited capacity is an explicit value")
    void unlimitedIsExplicit() {
        assertThat(Capacity.unlimited()).isEqualTo(Capacity.unlimited()).isInstanceOf(Capacity.Unlimited.class);
    }

    @Test
    @DisplayName("limited capacity holds places and substitutes")
    void limitedHoldsPlacesAndSubstitutes() {
        Capacity capacity = Capacity.limited(15, Substitutes.limited(3));

        assertThat(capacity).isEqualTo(new Capacity.Limited(15, new Substitutes.Limited(3)));
    }

    @Test
    @DisplayName("limited capacity needs at least one place and substitutes")
    void limitedNeedsPlaces() {
        assertThatThrownBy(() -> Capacity.limited(0, Substitutes.none())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Capacity.limited(-1, Substitutes.none())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Capacity.limited(1, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("substitutes are none, limited or unlimited, and none is zero substitutes")
    void substitutesVariants() {
        assertThat(Substitutes.none()).isEqualTo(Substitutes.limited(0)).isEqualTo(new Substitutes.Limited(0));
        assertThat(Substitutes.limited(2)).isEqualTo(new Substitutes.Limited(2));
        assertThat(Substitutes.unlimited()).isEqualTo(new Substitutes.Unlimited()).isNotEqualTo(Substitutes.none());
        assertThatThrownBy(() -> Substitutes.limited(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("absent places mean unlimited capacity")
    void absentPlacesMeanUnlimited() {
        assertThat(Capacity.ofNullable(null, null)).isEqualTo(Capacity.unlimited());
    }

    @Test
    @DisplayName("absent substitutes of a limited capacity mean unlimited substitutes")
    void absentSubstitutesMeanUnlimited() {
        assertThat(Capacity.ofNullable(15, null)).isEqualTo(Capacity.limited(15, Substitutes.unlimited()));
    }

    @Test
    @DisplayName("zero substitutes mean none, other counts are limited")
    void presentSubstitutes() {
        assertThat(Capacity.ofNullable(15, 0)).isEqualTo(Capacity.limited(15, Substitutes.none()));
        assertThat(Capacity.ofNullable(15, 3)).isEqualTo(Capacity.limited(15, Substitutes.limited(3)));
    }

    @Test
    @DisplayName("boundary accessors are the inverse of ofNullable")
    void boundaryAccessors() {
        assertThat(Capacity.unlimited().isLimited()).isFalse();
        assertThat(Capacity.unlimited().placesOrNull()).isNull();
        assertThat(Capacity.unlimited().substitutesOrNull()).isNull();

        assertThat(Capacity.ofNullable(15, null).isLimited()).isTrue();
        assertThat(Capacity.ofNullable(15, null).placesOrNull()).isEqualTo(15);
        assertThat(Capacity.ofNullable(15, null).substitutesOrNull()).isNull();
        assertThat(Capacity.ofNullable(15, 0).substitutesOrNull()).isZero();
        assertThat(Capacity.ofNullable(15, 3).substitutesOrNull()).isEqualTo(3);
    }

    @Test
    @DisplayName("substitutes without places are refused")
    void substitutesWithoutPlacesRefused() {
        assertThatThrownBy(() -> Capacity.ofNullable(null, 3))
                .isInstanceOf(SubstitutesWithoutCapacityException.class)
                .satisfies(e -> assertThat(((SubstitutesWithoutCapacityException) e).field())
                        .isEqualTo("busSubstitutes"));
    }

    @Test
    @DisplayName("refusal of substitutes without places names the given field")
    void substitutesWithoutPlacesRefusedOnGivenField() {
        assertThatThrownBy(() -> Capacity.ofNullable(null, 3, "accommodationSubstitutes"))
                .isInstanceOf(SubstitutesWithoutCapacityException.class)
                .satisfies(e -> assertThat(((SubstitutesWithoutCapacityException) e).field())
                        .isEqualTo("accommodationSubstitutes"));
    }
}
