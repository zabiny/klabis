@spec:event-carpooling
Feature: Cars in the combined transport
  In an event with the "Kombinovaná" transport members who want transport ride the club bus in the order of their
  requests or sit in a car offered by another member. Sitting in a car frees a bus seat for the next member.
  Eva offers a car, Tomáš and Jan ask for transport; Jan is a member as well.

  Background:
    Given an active fee selection campaign offers type "Basic"
    And Jan has assigned Eva to type "Basic"

  Rule: Sitting in a car takes the member out of the bus order

    # One journey: the car offer, the seat that frees a bus seat, and the driver leaving cover three spec scenarios
    # ("Seating in a car frees a bus seat", "Leaving a car returns the member to the bus order", "Passenger takes a seat").
    Scenario: A car passenger frees a bus seat until the driver unregisters and the passenger returns to the bus order
      Given event "Combined cup" is open for registration with combined transport of 1 bus seat and 0 substitutes
      And Tomáš has asked for shared transport to event "Combined cup"
      And Jan has asked for shared transport to event "Combined cup"
      When Eva registers for event "Combined cup" in category "M21" offering a car with 3 seats
      Then Eva is registered for event "Combined cup" in category "M21"
      When Tomáš takes a seat in the car of Eva at event "Combined cup"
      Then Jan sees Tomáš in the car of Eva in the registrations of event "Combined cup"
      And Jan sees these shared transport statuses in the registrations of event "Combined cup":
        | member | transport |
        | Jan    | autobus   |
      When Eva unregisters from event "Combined cup"
      Then Jan sees these shared transport statuses in the registrations of event "Combined cup":
        | member | transport      |
        | Tomáš  | autobus        |
        | Jan    | zatím neusazen |
