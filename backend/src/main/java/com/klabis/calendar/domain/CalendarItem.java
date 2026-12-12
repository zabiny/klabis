package com.klabis.calendar.domain;

import com.klabis.calendar.CalendarItemId;
import com.klabis.common.domain.KlabisAggregateRoot;
import io.soabase.recordbuilder.core.RecordBuilder;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import org.springframework.util.Assert;

import java.time.LocalDate;

/**
 * Abstract aggregate root for calendar items.
 * <p>
 * Subtypes express the two distinct roles:
 * - {@link ManualCalendarItem} — created, updated and deleted by users
 * - {@link EventCalendarItem} — read-only, lifecycle tied to an Event
 * <p>
 * {@link #assertCanBeDeleted()} is abstract: each subtype declares whether deletion is allowed.
 */
@AggregateRoot
public abstract class CalendarItem extends KlabisAggregateRoot<CalendarItem, CalendarItemId> {

    // ========== Nested Command Records ==========

    @RecordBuilder
    public record CreateCalendarItem(
            @NotBlank(message = "Název položky kalendáře je povinný")
            @Size(max = 200, message = "Název položky kalendáře nesmí být delší než 200 znaků")
            String name,

            @Size(max = 1000, message = "Popis položky kalendáře nesmí být delší než 1000 znaků")
            String description,

            @NotNull(message = "Datum začátku je povinné")
            LocalDate startDate,

            @NotNull(message = "Datum konce je povinné")
            LocalDate endDate
    ) {}

    @RecordBuilder
    public record UpdateCalendarItem(
            @NotBlank(message = "Název položky kalendáře je povinný")
            @Size(max = 200, message = "Název položky kalendáře nesmí být delší než 200 znaků")
            String name,

            @Size(max = 1000, message = "Popis položky kalendáře nesmí být delší než 1000 znaků")
            String description,

            @NotNull(message = "Datum začátku je povinné")
            LocalDate startDate,

            @NotNull(message = "Datum konce je povinné")
            LocalDate endDate
    ) {}

    @Identity
    private final CalendarItemId id;

    String name;
    String description;
    LocalDate startDate;
    LocalDate endDate;

    CalendarItem(
            CalendarItemId id,
            String name,
            String description,
            LocalDate startDate,
            LocalDate endDate) {

        this.id = id;
        this.name = name;
        this.description = description;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    // ========== Shared Validation ==========

    static void validateName(String name) {
        Assert.hasText(name, "Calendar item name is required");
    }

    static void validateStartDate(LocalDate startDate) {
        Assert.notNull(startDate, "Start date is required");
    }

    static void validateEndDate(LocalDate endDate) {
        Assert.notNull(endDate, "End date is required");
    }

    static void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new CalendarItemEndBeforeStartException();
        }
    }

    static String normalizeDescription(String description) {
        return description != null && description.isBlank() ? null : description;
    }

    // ========== Abstract Domain Method ==========

    public abstract void assertCanBeDeleted();

    // ========== Getters ==========

    @Override
    public CalendarItemId getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}
