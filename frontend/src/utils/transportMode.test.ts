import {describe, expect, it} from 'vitest';
import {transportHintText, transportLayout, transportStatusText, type TransportMode} from './transportMode';

describe('transportStatusText', () => {
    it.each<[TransportMode, string, string]>([
        ['COMBINED', 'PLACE', 'autobus'],
        ['COMBINED', 'SUBSTITUTE', 'náhradník do autobusu'],
        ['COMBINED', 'NONE', 'zatím neusazen'],
        ['CARPOOL', 'PLACE', 'zatím neusazen'],
        ['CARPOOL', 'SUBSTITUTE', 'zatím neusazen'],
        ['CARPOOL', 'NONE', 'zatím neusazen'],
        ['CLUB_BUS', 'PLACE', 'má místo'],
        ['CLUB_BUS', 'SUBSTITUTE', 'náhradník'],
        ['CLUB_BUS', 'NONE', 'již není kapacita pro dopravu'],
        ['NONE', 'PLACE', 'má místo'],
        ['NONE', 'SUBSTITUTE', 'náhradník'],
        ['NONE', 'NONE', 'již není kapacita pro dopravu'],
    ])('in mode %s words status %s as "%s"', (mode, status, text) => {
        expect(transportStatusText(mode, status)).toBe(text);
    });

    it('words the status by the allocation alone when the mode is unknown', () => {
        expect(transportStatusText(undefined, 'PLACE')).toBe('má místo');
    });

    it.each<[TransportMode]>([['CLUB_BUS'], ['CARPOOL'], ['COMBINED']])('has no text without a status in mode %s', (mode) => {
        expect(transportStatusText(mode, undefined)).toBeUndefined();
    });
});

describe('transportHintText', () => {
    it('has no texts without a hint', () => {
        expect(transportHintText(undefined, 'COMBINED')).toEqual({});
    });

    it('tells the free places of the bus', () => {
        expect(transportHintText({status: 'PLACE', freePlaces: 3}, 'CLUB_BUS')).toEqual({bus: 'Volná místa: 3'});
    });

    it('has no bus text for a place without a number of free places', () => {
        expect(transportHintText({status: 'PLACE'}, 'CLUB_BUS')).toEqual({});
    });

    it.each<[TransportMode, string]>([
        ['CLUB_BUS', 'Kapacita je naplněna, budete náhradník'],
        ['COMBINED', 'Kapacita autobusu je naplněna, budete náhradník do autobusu, pokud si nevyberete místo v autě'],
    ])('in mode %s words a substitute', (mode, bus) => {
        expect(transportHintText({status: 'SUBSTITUTE', freePlaces: 0}, mode)).toEqual({bus});
    });

    it('tells that there is no capacity', () => {
        expect(transportHintText({status: 'NONE'}, 'CLUB_BUS')).toEqual({bus: 'již není kapacita pro dopravu'});
    });

    it('tells the free seats in cars', () => {
        expect(transportHintText({carFreeSeats: 3}, 'CARPOOL')).toEqual({
            cars: 'V autech jsou volná 3 místa. Auto si vyberete na záložce Doprava po přihlášení.',
        });
    });

    it('gives both texts for a bus and cars', () => {
        expect(transportHintText({status: 'PLACE', freePlaces: 1, carFreeSeats: 1}, 'COMBINED')).toEqual({
            bus: 'Volné místo: 1',
            cars: 'V autech je volné 1 místo. Auto si vyberete na záložce Doprava po přihlášení.',
        });
    });
});

describe('transportLayout', () => {
    const member = (id: string, transportStatus: string, carId?: string) => ({id, transportStatus, carId});
    const members = [member('a', 'PLACE'), member('b', 'SUBSTITUTE'), member('c', 'NONE'), member('d', 'PLACE', 'car-1')];
    const ids = (list: readonly {id: string}[] | undefined) => list?.map(m => m.id);
    const noCars = {limited: true, hasCarsOrOffer: false};

    it.each<[TransportMode]>([['CLUB_BUS'], ['COMBINED']])('in mode %s puts only placed members on a limited bus', (mode) => {
        const layout = transportLayout(mode, members, noCars);
        expect(ids(layout.bus)).toEqual(['a']);
        expect(ids(layout.unplaced)).toEqual(['b', 'c']);
    });

    it('puts every member without a car on an unlimited bus', () => {
        const layout = transportLayout('COMBINED', members, {limited: false, hasCarsOrOffer: false});
        expect(ids(layout.bus)).toEqual(['a', 'b', 'c']);
        expect(layout.unplaced).toEqual([]);
    });

    it.each<[TransportMode]>([['CARPOOL'], ['NONE']])('has no bus in mode %s', (mode) => {
        const layout = transportLayout(mode, members, {limited: false, hasCarsOrOffer: false});
        expect(layout.bus).toBeUndefined();
        expect(ids(layout.unplaced)).toEqual(['a', 'b', 'c']);
    });

    it('lists a member seated in a car in neither list', () => {
        const layout = transportLayout('COMBINED', [member('d', 'PLACE', 'car-1')], noCars);
        expect(layout.bus).toEqual([]);
        expect(layout.unplaced).toEqual([]);
    });

    it.each<[TransportMode, boolean, boolean]>([
        ['CARPOOL', false, true],
        ['COMBINED', false, true],
        ['CLUB_BUS', false, false],
        ['CLUB_BUS', true, true],
        ['NONE', false, false],
    ])('in mode %s with cars or an offer %s shows cars: %s', (mode, hasCarsOrOffer, carsShown) => {
        expect(transportLayout(mode, [], {limited: false, hasCarsOrOffer}).carsShown).toBe(carsShown);
    });
});
