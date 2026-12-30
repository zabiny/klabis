import type {ErrorType} from '../api/apiError';
import type {components} from '../api/klabisApi';
import {formatMoney, parseMoney} from '../utils/money.ts';

export function czechPlural(count: number, one: string, few: string, many: string): string {
    if (count === 1) return one;
    if (count >= 2 && count <= 4) return few;
    return many;
}

export type ErrorParams = Record<string, unknown>;

const UNEXPECTED_ERROR_TEXT = 'Došlo k neočekávané chybě. Zkuste to prosím znovu.';
const NOT_FOUND_TEXT = 'Požadovaná položka nebyla nalezena.';

const eventStatusNames = {
    ACTIVE: 'Aktivní',
    FINISHED: 'Ukončeno',
    CANCELLED: 'Zrušeno',
    DRAFT: 'Koncept',
} as const;

const nonEmptyString = (value: unknown): string | undefined =>
    typeof value === 'string' && value !== '' ? value : undefined;

const finiteNumber = (value: unknown): number | undefined =>
    typeof value === 'number' && Number.isFinite(value) ? value : undefined;

/** Unlike `formatMoney`, gives nothing for a missing amount, so a message can leave it out. */
const messageAmount = (value: unknown): string | undefined =>
    parseMoney(value) ? formatMoney(value) : undefined;

const syncStatusNames = {
    NEW: 'Nový',
    IN_SYNC: 'V synchronizaci',
    RETRYING: 'Opakovaný pokus',
    CONFLICT: 'Konflikt',
    FAILED: 'Selhalo',
    RETIRED: 'Ukončeno',
} as const;

const resolutionNames = {
    INWARD: 'Převzít z externího systému',
    OUTWARD: 'Zapsat do externího systému',
    ACCEPT_DIVERGENCE: 'Ponechat obě verze',
} as const;

const invitationStatusNames = {
    ACCEPTED: 'přijata',
    REJECTED: 'odmítnuta',
    CANCELLED: 'zrušena',
} as const;

const joinCzech = (items: string[]): string =>
    items.length <= 1 ? items.join('') : `${items.slice(0, -1).join(', ')} a ${items[items.length - 1]}`;

const passwordContainTexts: Record<string, string> = {
    MISSING_UPPERCASE: 'velké písmeno',
    MISSING_LOWERCASE: 'malé písmeno',
    MISSING_DIGIT: 'číslici',
    MISSING_SPECIAL_CHARACTER: 'speciální znak',
};

const passwordForbiddenTexts: Record<string, string> = {
    CONTAINS_FIRST_NAME: 'vaše jméno',
    CONTAINS_LAST_NAME: 'vaše příjmení',
    CONTAINS_REGISTRATION_NUMBER: 'vaše registrační číslo',
};

const describePasswordViolations = (violations: unknown, minLength: unknown): string => {
    const list = Array.isArray(violations) ? violations.filter((v): v is string => typeof v === 'string') : [];
    if (list.includes('REQUIRED')) return 'Heslo je povinné.';
    const length = finiteNumber(minLength);
    const musts: string[] = [];
    if (list.includes('TOO_SHORT')) {
        musts.push(length !== undefined
            ? `mít alespoň ${length} ${czechPlural(length, 'znak', 'znaky', 'znaků')}`
            : 'být delší');
    }
    const contains = list.filter((v) => Object.hasOwn(passwordContainTexts, v)).map((v) => passwordContainTexts[v]);
    if (contains.length > 0) musts.push(`obsahovat ${joinCzech(contains)}`);
    const forbidden = list.filter((v) => Object.hasOwn(passwordForbiddenTexts, v)).map((v) => passwordForbiddenTexts[v]);
    const sentences: string[] = [];
    if (musts.length > 0) sentences.push(`Heslo musí ${musts.join(', ')}.`);
    if (forbidden.length > 0) sentences.push(`Heslo nesmí obsahovat ${joinCzech(forbidden)}.`);
    return sentences.length > 0 ? sentences.join(' ') : 'Heslo nesplňuje požadavky na složitost.';
};

const syncEntityTypeNames = {
    EVENT: 'Akce',
    DISCIPLINE: 'Disciplína',
    MEMBER: 'Člen',
    EVENT_REGISTRATION: 'Přihláška na akci',
} as const;

const authorityName = (code: string): string | undefined => getPermissionInfo(code)?.label;

const errorTypes: Record<ErrorType, (params: ErrorParams) => string> = {
    '/errors/validation-failed': () => 'Zadané údaje nejsou platné. Zkontrolujte formulář a zkuste to znovu.',
    '/errors/invalid-request': () => 'Požadavek se nepodařilo zpracovat. Zkontrolujte zadané údaje a zkuste to znovu.',
    '/errors/unauthorized': () => 'Platnost přihlášení vypršela. Přihlaste se prosím znovu.',
    '/errors/forbidden': () => 'K této akci nemáte oprávnění.',
    '/errors/account-inactive': () => 'Váš účet je deaktivován. Kontaktujte prosím administrátora.',
    '/errors/not-found': () => NOT_FOUND_TEXT,
    '/errors/conflict': () => 'Akci nelze provést, protože je v rozporu s aktuálním stavem dat.',
    '/errors/concurrent-update': () => 'Data mezitím změnil někdo jiný. Načtěte stránku znovu a zopakujte změnu.',
    '/errors/unexpected': () => UNEXPECTED_ERROR_TEXT,
    '/errors/substitutes-without-capacity': () => 'Náhradníky lze zadat jen spolu s kapacitou.',
    '/errors/voting-deadline-not-in-future': () => 'Uzávěrka výběru musí být v budoucnosti.',
    '/errors/voting-deadline-in-past': () => 'Uzávěrka výběru nesmí být v minulosti.',
    '/errors/ranking-not-verified': () => 'Žebříček se nepodařilo ověřit',
    '/errors/duplicate-payment-rule': ({eventTypeName, rankingLabel}) =>
        eventTypeName && rankingLabel
            ? `Pravidlo pro typ akce „${eventTypeName}“ a žebříček „${rankingLabel}“ již v tomto typu členského příspěvku existuje.`
            : 'Pravidlo pro tuto kombinaci typu akce a žebříčku již v tomto typu členského příspěvku existuje.',
    '/errors/payment-rule-not-found': ({eventTypeName, rankingLabel}) =>
        eventTypeName && rankingLabel
            ? `Pravidlo pro typ akce „${eventTypeName}“ a žebříček „${rankingLabel}“ nebylo nalezeno.`
            : 'Pravidlo pro tuto kombinaci typu akce a žebříčku nebylo nalezeno.',
    '/errors/payment-rule-value-missing': ({ruleType}) => {
        if (ruleType === 'PERCENTAGE') return 'Vyplňte procento spoluúčasti.';
        if (ruleType === 'FIXED_AMOUNT') return 'Vyplňte fixní částku spoluúčasti.';
        return 'Vyplňte hodnotu pravidla spoluúčasti.';
    },
    '/errors/negative-payment-rule-percentage': ({percent}) =>
        `Procento spoluúčasti nesmí být záporné (zadáno ${percent} %).`,
    '/errors/active-campaign-exists': () => 'Již existuje aktivní kampaň volby členského příspěvku. Nejprve ji uzavřete.',
    '/errors/campaign-closed': () => 'Kampaň je již uzavřena, změnu nelze provést.',
    '/errors/campaign-already-processed': () => 'Kampaň již byla zpracována, akci nelze zopakovat.',
    '/errors/snapshot-frozen': () => 'Typ členského příspěvku je součástí vyhlášené kampaně a již ji nelze měnit.',
    '/errors/voting-closed': () => 'Uzávěrka výběru v této kampani již uplynula.',
    '/errors/membership-fee-type-not-found': () => 'Typ členského příspěvku nebyl nalezen.',
    '/errors/membership-fee-group-not-found': () => 'Skupina členských příspěvků nebyla nalezena.',
    '/errors/fee-selection-campaign-not-found': ({year}) =>
        year !== undefined && year !== null
            ? `Kampaň volby členského příspěvku pro rok ${year} nebyla nalezena.`
            : 'Kampaň volby členského příspěvku nebyla nalezena.',
    '/errors/member-not-found': () => 'Člen nebyl nalezen.',
    '/errors/legal-guardian-not-found': () => 'Zákonný zástupce nebyl nalezen.',
    '/errors/email-required': () => 'Vyplňte e-mail.',
    '/errors/phone-required': () => 'Vyplňte telefon.',
    '/errors/address-required': () => 'Vyplňte adresu.',
    '/errors/birth-number-required': () => 'Vyplňte rodné číslo.',
    '/errors/guardian-required': () => 'Nezletilý člen musí mít alespoň jednoho zákonného zástupce.',
    '/errors/birth-number-not-allowed': () => 'Rodné číslo lze zadat jen u členů z České republiky.',
    '/errors/invalid-birth-number': () => 'Rodné číslo není platné.',
    '/errors/invalid-bank-account-number': () => 'Číslo bankovního účtu není platné.',
    '/errors/invalid-email-address': () => 'E-mailová adresa není platná.',
    '/errors/invalid-phone-number': () => 'Telefonní číslo není platné.',
    '/errors/invalid-nationality': () => 'Státní příslušnost není platný kód státu.',
    '/errors/invalid-address-country': () => 'Stát v adrese není platný kód státu.',
    '/errors/date-of-birth-in-future': () => 'Datum narození nesmí být v budoucnosti.',
    '/errors/medical-course-validity-not-after-completion': () =>
        'Platnost zdravotního kurzu musí být později než datum jeho absolvování.',
    '/errors/member-already-suspended': () => 'Člen je již pozastaven.',
    '/errors/member-already-active': () => 'Člen je již aktivní.',
    '/errors/not-sole-guardian-group': () => 'Skupinu lze pozastavit společně se zástupcem jen tehdy, když je zástupce jejím jediným zákonným zástupcem.',
    '/errors/suspension-blocked': () => 'Členství nelze pozastavit, dokud není vyřešeno vlastnictví skupin nebo dluh člena.',
    '/errors/adult-member-cannot-have-guardians': () => 'Zletilý člen nemůže mít zákonné zástupce.',
    '/errors/minor-cannot-take-over-guardian': () => 'Nezletilý člen nemůže převzít roli zákonného zástupce.',
    '/errors/registration-number-already-in-use': ({registrationNumber}) =>
        registrationNumber
            ? `Registrační číslo ${registrationNumber} již používá jiný člen.`
            : 'Registrační číslo již používá jiný člen.',
    '/errors/no-free-registration-number': ({birthYear, gender}) => {
        const year = finiteNumber(birthYear);
        const whom = gender === 'MALE' ? 'muže' : gender === 'FEMALE' ? 'ženy' : undefined;
        return whom && year !== undefined
            ? `Pro ${whom} ročníku ${year} už není volné registrační číslo.`
            : 'Pro tento ročník už není volné registrační číslo.';
    },
    '/errors/account-activation-not-available': () => 'Aktivaci účtu nelze pro tohoto člena provést.',
    '/errors/legal-guardian-email-already-in-use': ({email}) =>
        email
            ? `E-mail ${email} již používá jiný uživatel.`
            : 'Tento e-mail již používá jiný uživatel.',
    '/errors/guardian-not-found': () => 'Vybraný uživatel nemůže být zákonným zástupcem.',
    '/errors/legal-guardian-group-without-guardian': () => 'Skupina zákonných zástupců musí mít alespoň jednoho zákonného zástupce.',
    '/errors/only-minors-allowed': () => 'Tuto akci lze provést jen u nezletilých členů.',
    '/errors/event-not-found': () => 'Akce nebyla nalezena.',
    '/errors/oris-event-not-found': ({orisId}) =>
        orisId !== undefined && orisId !== null
            ? `Akce s ORIS ID ${orisId} nebyla v ORISu nalezena.`
            : 'Akce nebyla v ORISu nalezena.',
    '/errors/discipline-not-found': () => 'Disciplína nebyla nalezena.',
    '/errors/oris-discipline-not-found': ({orisId}) =>
        orisId !== undefined && orisId !== null
            ? `Disciplína s ORIS ID ${orisId} nebyla v ORISu nalezena.`
            : 'Disciplína nebyla v ORISu nalezena.',
    '/errors/event-type-not-found': () => 'Typ akce nebyl nalezen.',
    '/errors/category-preset-not-found': () => 'Předvolba kategorií nebyla nalezena.',
    '/errors/registration-not-found': () => 'Přihláška nebyla nalezena.',
    '/errors/coordinator-not-found': () => 'Koordinátor nebyl nalezen.',
    '/errors/duplicate-registration': ({eventName}) =>
        eventName
            ? `Na akci „${eventName}“ již existuje přihláška.`
            : 'Na tuto akci již existuje přihláška.',
    '/errors/discipline-not-editable': ({disciplineName}) =>
        disciplineName
            ? `Disciplínu „${disciplineName}“ nelze upravit.`
            : 'Disciplínu nelze upravit.',
    '/errors/discipline-not-archived': ({disciplineName}) =>
        disciplineName
            ? `Disciplína „${disciplineName}“ není archivovaná.`
            : 'Disciplína není archivovaná.',
    '/errors/oris-discipline-already-mapped': ({eventTypeName}) =>
        eventTypeName
            ? `Tato disciplína z ORISu je již přiřazena typu akce „${eventTypeName}“.`
            : 'Tato disciplína z ORISu je již přiřazena jinému typu akce.',
    '/errors/event-type-in-use': ({eventNames}) => {
        const names = Array.isArray(eventNames) ? eventNames.filter((n): n is string => typeof n === 'string' && n !== '') : [];
        return names.length > 0
            ? `Typ akce nelze smazat, používají ho akce: ${names.join(', ')}.`
            : 'Typ akce nelze smazat, protože ho používají akce.';
    },
    '/errors/event-type-name-already-exists': ({name}) =>
        name
            ? `Typ akce s názvem „${name}“ již existuje.`
            : 'Typ akce s tímto názvem již existuje.',
    '/errors/event-sync-needs-resolution': ({orisId}) =>
        orisId !== undefined && orisId !== null
            ? `Synchronizace akce s ORIS ID ${orisId} vyžaduje ruční vyřešení rozdílů.`
            : 'Synchronizace akce vyžaduje ruční vyřešení rozdílů.',
    '/errors/member-registration-blocked': () => 'Přihlášení člena na akci není možné.',
    '/errors/duplicate-category-name': ({categoryName}) =>
        categoryName
            ? `Kategorie „${categoryName}“ je v akci uvedena vícekrát.`
            : 'Název kategorie je v akci uveden vícekrát.',
    '/errors/duplicate-category-oris-id': () => 'ORIS ID kategorie je v akci uvedeno vícekrát.',
    '/errors/registration-deadline-after-event-date': () => 'Termín přihlášek nesmí být po datu konání akce.',
    '/errors/finished-event-cannot-be-updated': () => 'Ukončenou akci nelze upravovat.',
    '/errors/cancelled-event-cannot-be-updated': () => 'Zrušenou akci nelze upravovat.',
    '/errors/category-required': () => 'Vyberte kategorii.',
    '/errors/unregister-reason-required': () => 'Uveďte důvod odhlášení.',
    '/errors/category-not-available': () => 'Vybraná kategorie není na této akci k dispozici.',
    '/errors/event-not-active-for-registration': () => 'Na tuto akci se nelze přihlásit, protože není aktivní.',
    '/errors/registration-deadline-passed': () => 'Termín přihlášek na tuto akci již vypršel.',
    '/errors/registration-closed-after-event-date': () => 'Přihlášky na akci jsou uzavřeny, protože akce již proběhla.',
    '/errors/excuse-event-not-active': () => 'Omluvit se lze jen z aktivní akce.',
    '/errors/carpool-event-not-active': () => 'Auta lze nabízet a upravovat jen u aktivní akce.',
    '/errors/carpool-closed-event-started': () => 'Od dne konání akce již nelze auta nabízet ani měnit.',
    '/errors/carpool-mode-without-cars': () => 'Tato akce nepoužívá dopravu auty.',
    '/errors/carpool-driver-excused': () => 'Omluvený člen nemůže nabízet auto.',
    '/errors/carpool-car-only-own-registration': () => 'Auto lze nabídnout jen u vlastní přihlášky.',
    '/errors/carpool-already-driver': () => 'Auto již nabízíte, můžete ho jen upravit nebo zrušit.',
    '/errors/car-seats-below-passengers': ({passengers}) =>
        `Počet míst nesmí být menší než počet spolujezdců${typeof passengers === 'number' ? ` (${passengers})` : ''}.`,
    '/errors/car-seating-car-full': () => 'Auto je již plné.',
    '/errors/car-seating-member-not-registered': () => 'Člen není přihlášen na akci.',
    '/errors/car-seating-member-excused': () => 'Omluvený člen nemůže přisednout do auta.',
    '/errors/car-seating-member-without-transport': () => 'Člen nemá zájem o dopravu.',
    '/errors/car-seating-member-is-driver': () => 'Řidič nemůže být spolujezdcem.',
    '/errors/car-seating-passenger-not-in-car': () => 'Člen v tomto autě nesedí.',
    '/errors/car-not-found': () => 'Auto nebylo nalezeno, možná již bylo zrušeno.',
    '/errors/excuse-before-registration-deadline': () => 'Před koncem termínu přihlášek se nelze omluvit, odhlaste se z akce.',
    '/errors/excuse-after-event-date': () => 'Po dni konání akce se již nelze omluvit.',
    '/errors/presence-event-not-active': () => 'Prezenci lze zapisovat jen u aktivní nebo ukončené akce.',
    '/errors/presence-before-event-date': () => 'Prezenci lze zapisovat až od prvního dne akce.',
    '/errors/presence-excused-registration': () => 'Omluvenému členovi nelze zapsat prezenci.',
    '/errors/si-card-rental-not-allowed': () => 'Půjčení SI čipu není u této akce možné.',
    '/errors/si-card-number-required': () => 'Vyplňte číslo SI čipu.',
    '/errors/invalid-event-status-transition': ({from, to}) => {
        const fromName = typeof from === 'string' && Object.hasOwn(eventStatusNames, from) ? eventStatusNames[from as keyof typeof eventStatusNames] : undefined;
        const toName = typeof to === 'string' && Object.hasOwn(eventStatusNames, to) ? eventStatusNames[to as keyof typeof eventStatusNames] : undefined;
        return fromName && toName
            ? `Stav akce nelze změnit z „${fromName}“ na „${toName}“.`
            : 'Stav akce nelze v tuto chvíli změnit.';
    },
    '/errors/unknown-event-category': () => 'Akce neobsahuje zadanou kategorii.',
    '/errors/invalid-oris-registration-deadlines': ({orisId}) =>
        orisId !== undefined && orisId !== null
            ? `Termíny přihlášek akce s ORIS ID ${orisId} v ORISu nejsou platné.`
            : 'Termíny přihlášek akce v ORISu nejsou platné.',
    '/errors/accommodation-list-access-denied': () => 'K seznamu ubytování nemáte přístup.',
    '/errors/shared-accommodation-not-offered': () => 'Sdílené ubytování u této akce není nabízeno.',
    '/errors/invalid-tag': () => 'Vybraný štítek nelze k tomuto objektu přiřadit.',
    '/errors/event-tags-not-changeable': () => 'Štítky lze měnit jen u zveřejněných akcí.',
    '/errors/scheduled-job-not-found': () => 'Naplánovaná úloha nebyla nalezena.',
    '/errors/job-already-running': () => 'Úloha už běží nebo čeká na spuštění.',
    '/errors/time-travel-not-active': () => 'Cestování v čase není aktivní, není co resetovat.',
    '/errors/calendar-item-not-found': () => 'Položka kalendáře nebyla nalezena.',
    '/errors/calendar-item-read-only': () => 'Tuto položku kalendáře nelze upravovat.',
    '/errors/calendar-item-end-before-start': () => 'Datum konce nesmí být před datem začátku.',
    '/errors/date-range-too-long': ({maxDays}) =>
        maxDays !== undefined && maxDays !== null && maxDays !== '' && Number.isFinite(Number(maxDays))
            ? `Zvolené období je příliš dlouhé, nejvýše může mít ${maxDays} ${czechPlural(Number(maxDays), 'den', 'dny', 'dnů')}.`
            : 'Zvolené období je příliš dlouhé.',
    '/errors/overdraft-limit-exceeded': ({memberName, chargeAmount, currentBalance, overdraftLimit}) => {
        const charge = messageAmount(chargeAmount);
        const balance = messageAmount(currentBalance);
        const limit = messageAmount(overdraftLimit);
        const member = nonEmptyString(memberName);
        const subject = member ? `Platbu${charge ? ` ${charge}` : ''} nelze zaznamenat na účet člena ${member}` : `Platbu${charge ? ` ${charge}` : ''} nelze zaznamenat na účet`;
        if (balance && limit) return `${subject}, protože by byl překročen povolený debet ${limit} (aktuální zůstatek ${balance}).`;
        if (limit) return `${subject}, protože by byl překročen povolený debet ${limit}.`;
        return `${subject}, protože by byl překročen povolený debet.`;
    },
    '/errors/transaction-already-reversed': ({memberName, amount}) => {
        const money = messageAmount(amount);
        const member = nonEmptyString(memberName);
        const transaction = money ? `Transakce ve výši ${money}` : 'Transakce';
        return member
            ? `${transaction} na účtu člena ${member} již byla stornována.`
            : `${transaction} již byla stornována.`;
    },
    '/errors/member-account-not-found': ({memberName}) =>
        nonEmptyString(memberName) ? `Účet člena ${memberName} nebyl nalezen.` : 'Účet člena nebyl nalezen.',
    '/errors/transaction-not-found': ({memberName}) =>
        nonEmptyString(memberName)
            ? `Transakce na účtu člena ${memberName} nebyla nalezena.`
            : 'Transakce nebyla nalezena.',
    '/errors/group-not-found': () => 'Skupina nebyla nalezena.',
    '/errors/cannot-remove-last-owner': ({groupName, memberName}) => {
        const group = nonEmptyString(groupName);
        const member = nonEmptyString(memberName);
        const where = group ? `Ze skupiny „${group}“` : 'Ze skupiny';
        return member
            ? `${where} nelze odebrat člena ${member}, protože je jejím posledním správcem.`
            : `${where} nelze odebrat posledního správce.`;
    },
    '/errors/direct-member-addition-not-allowed': ({groupName}) =>
        nonEmptyString(groupName)
            ? `Do skupiny „${groupName}“ nelze členy přidávat přímo, musí být pozváni.`
            : 'Do této skupiny nelze členy přidávat přímo, musí být pozváni.',
    '/errors/owner-cannot-be-member': ({groupName, memberName}) => {
        const group = nonEmptyString(groupName);
        const member = nonEmptyString(memberName);
        if (member) {
            return group
                ? `Člen ${member} je správcem skupiny „${group}“ a nemůže být zároveň jejím členem.`
                : `Člen ${member} je správcem skupiny a nemůže být zároveň jejím členem.`;
        }
        return group
            ? `Správce skupiny „${group}“ nemůže být zároveň jejím členem.`
            : 'Správce skupiny nemůže být zároveň jejím členem.';
    },
    '/errors/member-already-in-group': ({groupName, memberName}) => {
        const group = nonEmptyString(groupName);
        const member = nonEmptyString(memberName);
        const who = member ? `Člen ${member} již je` : 'Člen již je';
        return group ? `${who} ve skupině „${group}“.` : `${who} v této skupině.`;
    },
    '/errors/member-not-in-group': ({groupName, memberName}) => {
        const group = nonEmptyString(groupName);
        const member = nonEmptyString(memberName);
        const who = member ? `Člen ${member} není` : 'Člen není';
        return group ? `${who} ve skupině „${group}“.` : `${who} v této skupině.`;
    },
    '/errors/not-invited-member': ({groupName}) =>
        nonEmptyString(groupName)
            ? `Do skupiny „${groupName}“ nejste pozváni.`
            : 'Do této skupiny nejste pozváni.',
    '/errors/cannot-invite-existing-member': ({groupName, memberName}) => {
        const group = nonEmptyString(groupName);
        const member = nonEmptyString(memberName);
        const who = member ? `Člen ${member} již je` : 'Člen již je';
        return group
            ? `${who} členem skupiny „${group}“, nelze ho pozvat.`
            : `${who} členem této skupiny, nelze ho pozvat.`;
    },
    '/errors/duplicate-pending-invitation': ({groupName, memberName}) => {
        const group = nonEmptyString(groupName);
        const member = nonEmptyString(memberName);
        const who = member ? `Člen ${member} již má` : 'Člen již má';
        return group
            ? `${who} do skupiny „${group}“ čekající pozvánku.`
            : `${who} do této skupiny čekající pozvánku.`;
    },
    '/errors/cannot-promote-non-member-to-owner': ({groupName, memberName}) => {
        const group = nonEmptyString(groupName);
        const member = nonEmptyString(memberName);
        const who = member ? `Člen ${member} není` : 'Člen není';
        return group
            ? `${who} členem skupiny „${group}“, proto ho nelze povýšit na správce.`
            : `${who} členem této skupiny, proto ho nelze povýšit na správce.`;
    },
    '/errors/invitation-not-cancellable': ({invitationStatus}) =>
        typeof invitationStatus === 'string' && Object.hasOwn(invitationStatusNames, invitationStatus)
            ? `Pozvánku nelze zrušit, protože již byla ${invitationStatusNames[invitationStatus as keyof typeof invitationStatusNames]}.`
            : 'Pozvánku nelze zrušit.',
    '/errors/invitation-not-found': () => 'Pozvánka nebyla nalezena.',
    '/errors/member-already-in-training-group': ({groupName, memberName}) => {
        const group = nonEmptyString(groupName);
        const member = nonEmptyString(memberName);
        const who = member ? `Člen ${member} již trénuje` : 'Člen již trénuje';
        return group
            ? `${who} v tréninkové skupině „${group}“.`
            : `${who} v jiné tréninkové skupině.`;
    },
    '/errors/trainer-required': ({groupName}) =>
        nonEmptyString(groupName)
            ? `Tréninková skupina „${groupName}“ musí mít alespoň jednoho trenéra.`
            : 'Tréninková skupina musí mít alespoň jednoho trenéra.',
    '/errors/invalid-age-range': ({minAge, maxAge}) => {
        const min = finiteNumber(minAge);
        const max = finiteNumber(maxAge);
        return min !== undefined && max !== undefined
            ? `Maximální věk (${max}) nesmí být nižší než minimální věk (${min}).`
            : 'Maximální věk nesmí být nižší než minimální věk.';
    },
    '/errors/overlapping-age-range': ({minAge, maxAge, conflictingGroup}) => {
        const min = finiteNumber(minAge);
        const max = finiteNumber(maxAge);
        const group = nonEmptyString(conflictingGroup);
        const range = min !== undefined && max !== undefined ? `Věkové rozmezí ${min}–${max}` : 'Věkové rozmezí';
        return group
            ? `${range} se překrývá se skupinou „${group}“.`
            : `${range} se překrývá s jinou tréninkovou skupinou.`;
    },
    '/errors/user-not-found': () => 'Uživatel nebyl nalezen.',
    '/errors/cannot-remove-last-permission-manager': () =>
        'Nelze odebrat oprávnění správce — systém musí mít alespoň jednoho uživatele se správou oprávnění.',
    '/errors/admin-lockout': () =>
        'Změna by odebrala přístup ke správě oprávnění všem administrátorům. Alespoň jeden aktivní uživatel musí toto oprávnění zachovat.',
    '/errors/invalid-authority': ({authority}) =>
        nonEmptyString(authority) ? `Oprávnění „${authority}“ není platné.` : 'Zadané oprávnění není platné.',
    '/errors/incorrect-current-password': () => 'Zadané aktuální heslo je nesprávné.',
    '/errors/passwords-do-not-match': () => 'Hesla se neshodují.',
    '/errors/password-requirements-not-met': ({violations, minLength}) =>
        describePasswordViolations(violations, minLength),
    '/errors/invalid-token': () => 'Odkaz pro nastavení hesla není platný.',
    '/errors/token-expired': () => 'Platnost odkazu vypršela. Požádejte o nový odkaz.',
    '/errors/token-already-used': () => 'Tento odkaz již byl použit.',
    '/errors/insufficient-authority': () => 'K této akci nemáte dostatečné oprávnění.',
    '/errors/member-profile-required': () => 'Pro tuto akci musíte mít propojený členský profil.',
    '/errors/rate-limit-exceeded': () => 'Příliš mnoho požadavků. Zkuste to prosím za chvíli znovu.',
    '/errors/sync-record-needs-resolution': ({syncStatus}) =>
        typeof syncStatus === 'string' && Object.hasOwn(syncStatusNames, syncStatus)
            ? `Záznam synchronizace je ve stavu „${syncStatusNames[syncStatus as keyof typeof syncStatusNames]}“ a je třeba ho nejprve vyřešit.`
            : 'Záznam synchronizace je třeba nejprve vyřešit.',
    '/errors/sync-record-not-in-conflict': () => 'Záznam synchronizace není v konfliktu.',
    '/errors/conflict-not-acknowledged': () => 'Konflikt je nejprve nutné potvrdit.',
    '/errors/sync-record-not-failed': () => 'Záznam synchronizace nemá stav selhání, nelze ho resetovat.',
    '/errors/sync-record-claimed': () => 'Záznam právě zpracovává jiná synchronizace. Zkuste to za chvíli znovu.',
    '/errors/unsupported-resolution': ({resolution}) =>
        typeof resolution === 'string' && Object.hasOwn(resolutionNames, resolution)
            ? `Způsob řešení „${resolutionNames[resolution as keyof typeof resolutionNames]}“ není pro tento záznam podporován.`
            : 'Zvolený způsob řešení není pro tento záznam podporován.',
    '/errors/sync-record-not-found': () => 'Záznam synchronizace nebyl nalezen.',
    '/errors/sync-record-not-enrolled': () => 'Záznam není zařazen do synchronizace.',
    '/errors/notification-device-not-found': () => 'Zařízení pro notifikace nebylo nalezeno.',
    '/errors/notification-not-found': () => 'Notifikace nebyla nalezena.',
    '/errors/unknown-notification-category': () => 'Neznámá kategorie notifikací.',
    '/errors/duplicate-notification-category': () => 'Kategorie notifikací je uvedena vícekrát.',
    '/errors/field-authorization': () => 'Toto pole nemáte oprávnění měnit.',
    '/errors/authority-not-grantable-over-all': ({authorities}) => {
        const names = Array.isArray(authorities)
            ? authorities
                .map((a) => (typeof a === 'string' ? authorityName(a) : undefined))
                .filter((n): n is string => n !== undefined)
            : [];
        return names.length > 0
            ? `Oprávnění ${names.map((n) => `„${n}“`).join(', ')} nelze předat všem členům skupiny.`
            : 'Vybraná oprávnění nelze předat všem členům skupiny.';
    },
    '/errors/invalid-delegated-authority': ({authority}) => {
        const name = typeof authority === 'string' ? authorityName(authority) : undefined;
        return name
            ? `Oprávnění „${name}“ nelze skupině delegovat.`
            : 'Zvolené oprávnění nelze skupině delegovat.';
    },
    '/errors/unknown-sync-entity-type': ({entityType, externalSystem}) => {
        const entity = typeof entityType === 'string' && Object.hasOwn(syncEntityTypeNames, entityType)
            ? syncEntityTypeNames[entityType as keyof typeof syncEntityTypeNames]
            : undefined;
        const system = nonEmptyString(externalSystem);
        if (entity && system) return `Synchronizace typu „${entity}“ se systémem ${system} není podporována.`;
        if (entity) return `Synchronizace typu „${entity}“ není podporována.`;
        return 'Tento typ záznamu nelze synchronizovat.';
    },
};

export type SharedServiceStatus = Pick<components['schemas']['SharedServiceSummaryDto'], 'count' | 'interested' | 'free' | 'missing'>;

function sharedServiceStatus(title: string, {count, interested, free, missing = 0}: SharedServiceStatus): string {
    const interestedText = `${interested} ${interested === 1 ? 'zájemce' : 'zájemců'}`;
    if (interested === 0) {
        return `✔ ${title}: zatím nikdo nemá zájem`;
    }
    if (free == null) {
        return `✔ ${title}: zajištěno všech ${interestedText} (bez omezení)`;
    }
    if (missing > 0) {
        return `⚠ ${title}: zajištěno ${count} z ${interestedText}, chybí ${missing} ${czechPlural(missing, 'místo', 'místa', 'míst')}`;
    }
    const notSeated = interested - count;
    if (notSeated > 0) {
        return `ℹ ${title}: zajištěno ${count} z ${interestedText}, zatím neusazeno ${notSeated} (volných míst ${free})`;
    }
    return `✔ ${title}: zajištěni všichni (${count} z ${interestedText}, volných míst ${free})`;
}

const everyInterval = (count: number, unit: 'h' | 'min' | 's'): string => {
    if (count === 1) {
        return {h: 'každou hodinu', min: 'každou minutu', s: 'každou sekundu'}[unit];
    }
    return `${count < 5 ? 'každé' : 'každých'} ${count} ${unit}`;
};

const placesOf = (capacity: number): string => `${capacity} ${capacity === 1 ? 'místa' : 'míst'}`;

export const labels = {
    errorTypes,

    nav: {
        home: 'Domů',
        calendar: 'Kalendář',
        events: 'Akce',
        members: 'Členové',
        groups: 'Skupiny',
        'training-groups': 'Tréninkové skupiny',
        legalGuardianGroups: 'Zákonní zástupci',
        'category-presets': 'Šablony kategorií',
        'event-types': 'Typy akcí',
        disciplines: 'Disciplíny',
        'event-settings': 'Nastavení akcí',
        account: 'Finance',
        'membership-fee-types': 'Katalog typů členského příspěvku',
        'fee-selection-campaigns': 'Kampaň volby členského příspěvku',
        'membership-fees': 'Členské příspěvky',
        syncOverview: 'Synchronizace',
        attendanceOverview: 'Přehled účasti',
        tags: 'Štítky',
        settings: 'Nastavení',
        'application-management': 'Správa aplikace',
    },

    applicationManagement: {
        tabScheduledJobs: 'Naplánované úlohy',
    },

    scheduledJobs: {
        columns: {
            job: 'Úloha',
            schedule: 'Plán',
            lastRun: 'Poslední běh',
            nextRun: 'Příští běh',
            actions: 'Akce',
        },
        started: 'Úloha byla spuštěna.',
        actionUnavailable: 'Akce není dostupná',
        states: {
            RUNNING: 'Probíhá',
            WAITING: 'Čeká na spuštění',
        },
        results: {
            SUCCESS: 'Úspěch',
            FAILURE: 'Chyba',
        },
        notRunYet: 'Zatím neproběhla',
        noSchedule: 'Bez pravidelného plánu',
        noNextRun: 'Není naplánován',
        empty: 'Žádné naplánované úlohy',
        duration: (value: string): string => `trvání ${value}`,
        every: everyInterval,
        jobs: {
            'password-token-cleanup': {
                name: 'Promazání odkazů pro nastavení hesla',
                description: 'Odstraní vypršelé odkazy pro nastavení hesla.',
            },
            'minor-age-out': {
                name: 'Zpracování nově zletilých členů',
                description: 'Členy, kteří právě dosáhli 18 let, vyřadí ze skupin zákonných zástupců a poznamená, které údaje jim chybí.',
            },
            'event-completion': {
                name: 'Ukončení proběhlých akcí',
                description: 'Označí akce po datu konání jako ukončené.',
            },
            'fee-selection-deadline': {
                name: 'Uzavření volby členských příspěvků',
                description: 'Po uzávěrce výběru zaúčtuje roční příspěvky a vyhodnotí členy, kteří si nevybrali.',
            },
            'sync-history-retention': {
                name: 'Promazání historie synchronizace',
                description: 'Odstraní záznamy o pokusech o synchronizaci starší než doba uchování.',
            },
            'notification-retention': {
                name: 'Promazání starých notifikací',
                description: 'Odstraní notifikace starší než doba uchování.',
            },
            'sync-full-pass': {
                name: 'Úplná synchronizace',
                description: 'Projde všechny aktivní synchronizované záznamy a srovná je s ORIS.',
            },
            'sync-due-scan': {
                name: 'Synchronizace čekajících záznamů',
                description: 'Zpracuje záznamy, u kterých nastal čas další synchronizace s ORIS.',
            },
            'discipline-discovery': {
                name: 'Načtení nových disciplín z ORIS',
                description: 'Doplní disciplíny z ORIS, které v Klabisu ještě nejsou.',
            },
            'member-discovery': {
                name: 'Načtení nových členů z ORIS',
                description: 'Doplní nové členy klubu z ORIS, kteří v Klabisu ještě nejsou.',
            },
            'event-registration-discovery': {
                name: 'Načtení přihlášek z ORIS',
                description: 'Doplní z ORIS nové přihlášky na aktivní akce.',
            },
        } as Record<string, {name: string; description: string}>,
    },

    settings: {
        title: 'Nastavení',
        tabNotifications: 'Nastavení notifikací',
        unavailable: 'Nastavení není k dispozici.',
    },

    buttons: {
        submit: 'Odeslat',
        submitting: 'Odesílám...',
        importing: 'Importuji...',
        cancel: 'Zrušit',
        registerAsMember: 'Registrovat jako člena',
        close: 'Zavřít',
        retry: 'Zkusit znovu',
        logout: 'Odhlásit',
        unregister: 'Odhlásit',
        edit: 'Upravit',
        save: 'Uložit změny',
        saveChanges: 'Uložit změny',
        print: 'Tisknout',
        downloadCsv: 'Stáhnout CSV',
        accommodationList: 'Seznam pro ubytování',
        rollCall: 'Prezenčka',
        registeredList: 'Seznam přihlášených',
        transportList: 'Seznam na dopravu',
        registrationManagement: 'Správa přihlášek',
        savePermissions: 'Uložit oprávnění',
        sendRequest: 'Odeslat žádost',
        activateAccount: 'Aktivovat účet',
        setPassword: 'Nastavit heslo a aktivovat účet',
        addItem: 'Přidat',
        removeItem: 'Odebrat',
        accept: 'Přijmout',
        reject: 'Odmítnout',
        selectFromTemplates: 'Vybrat ze šablon',
    },

    /** Submit buttons of confirmation dialogs: a verb naming the action. */
    confirmLabels: {
        acceptInvitation: 'Přijmout pozvánku',
        acknowledgeSyncConflict: 'Potvrdit konflikt',
        archiveDiscipline: 'Archivovat',
        cancelCar: 'Zrušit auto',
        cancelEvent: 'Zrušit akci',
        cancelInvitation: 'Zrušit pozvánku',
        clearClubKey: 'Zahodit klíč',
        closeCampaign: 'Uzavřít kampaň',
        deleteCalendarItem: 'Smazat',
        deleteCategoryPreset: 'Smazat šablonu',
        deleteEventType: 'Smazat typ akce',
        deleteFeeType: 'Smazat typ příspěvku',
        deleteGroup: 'Smazat skupinu',
        deleteTrainingGroup: 'Smazat skupinu',
        discoverOrisRegistrations: 'Načíst přihlášky',
        excuseRegistration: 'Omluvit',
        leaveGroup: 'Opustit skupinu',
        publishEvent: 'Publikovat',
        rejectInvitation: 'Odmítnout pozvánku',
        removeChoice: 'Zrušit volbu',
        removeGroupMember: 'Odebrat',
        removeGroupOwner: 'Vrátit mezi členy',
        removeRule: 'Smazat pravidlo',
        removeTrainer: 'Odebrat trenéra',
        removeTrainingGroupMember: 'Odebrat',
        resetSyncRecord: 'Resetovat',
        restoreDiscipline: 'Obnovit',
        resumeMember: 'Reaktivovat',
        runScheduledJob: 'Spustit nyní',
        suspendMember: 'Ukončit členství',
        syncAllUpcomingFromOris: 'Synchronizovat',
        synchronizeNow: 'Synchronizovat',
        unregisterFromEvent: 'Odhlásit',
        withdrawExcuse: 'Zrušit omluvenku',
    } as Record<string, string>,

    templates: {
        runScheduledJob: 'Spustit nyní',
        advanceTime: '+1 den',
        resetTime: 'Reset',
        cancelEvent: 'Zrušit akci',
        unregisterFromEvent: 'Odhlásit se z akce',
        offerCar: 'Nabídnout auto',
        updateCar: 'Upravit auto',
        cancelCar: 'Zrušit auto',
        seatPassenger: 'Přisednout',
        unseatPassenger: 'Vystoupit',
        discoverOrisRegistrations: 'Načíst přihlášky z ORIS',
        editRegistration: 'Upravit přihlášku',
        showRegistrationDetail: 'Detail',
        excuseRegistration: 'Omluvit',
        withdrawExcuse: 'Zrušit omluvenku',
        updateEvent: 'Upravit',
        changeEventTags: 'Upravit štítky',
        changeCalendarItemTags: 'Upravit štítky',
        updateCalendarItem: 'Upravit',
        deleteCalendarItem: 'Smazat',
        registerForEvent: 'Přihlásit se',
        publishEvent: 'Publikovat',
        createEvent: 'Přidat akci',
        setClubKey: 'Zadat klíč',
        clearClubKey: 'Zahodit klíč klubu',
        importEvent: 'Importovat z ORIS',
        syncAllUpcomingFromOris: 'Synchronizovat všechny budoucí z ORIS',
        createCalendarItem: 'Přidat položku',
        suspendMember: 'Ukončit členství',
        resumeMember: 'Reaktivovat',
        sendMemberAccountActivation: 'Založit účet',
        updateMember: 'Upravit profil',
        registerMember: 'Registrovat člena',
        importFromOris: 'Synchronizovat s ORIS',
        createGroup: 'Vytvořit skupinu',
        updateGroup: 'Upravit název',
        deleteGroup: 'Smazat skupinu',
        removeGroupMember: 'Odebrat',
        inviteMember: 'Pozvat člena',
        createTrainingGroup: 'Vytvořit tréninkovou skupinu',
        updateTrainingGroup: 'Upravit skupinu',
        deleteTrainingGroup: 'Smazat tréninkovou skupinu',
        addTrainingGroupMember: 'Přidat člena',
        removeTrainingGroupMember: 'Odebrat',
        moveTrainingGroupMember: 'Přeřadit do jiné skupiny',
        addOwner: 'Přidat správce',
        addGroupOwner: 'Přidat správce',
        removeGroupOwner: 'Vrátit mezi členy',
        removeGroupOwnerStaysAsMember: 'Správce zůstane ve skupině jako člen.',
        leaveGroup: 'Opustit skupinu',
        leaveGroupConfirm: 'Opuštěním skupiny ztratíte členství ve skupině.',
        addTrainer: 'Přidat trenéra',
        removeTrainer: 'Odebrat trenéra',
        setLegalGuardianGroupGuardians: 'Upravit zástupce',
        setMemberLegalGuardians: 'Upravit zástupce',
        updateLegalGuardian: 'Upravit profil',
        cancelInvitation: 'Zrušit pozvánku',
        rejectInvitation: 'Odmítnout pozvánku',
        createCategoryPreset: 'Přidat šablonu',
        updateCategoryPreset: 'Upravit šablonu',
        deleteCategoryPreset: 'Smazat šablonu',
        createEventType: 'Přidat typ akce',
        updateEventType: 'Upravit typ akce',
        deleteEventType: 'Smazat typ akce',
        createDiscipline: 'Přidat disciplínu',
        updateDiscipline: 'Upravit disciplínu',
        archiveDiscipline: 'Archivovat disciplínu',
        restoreDiscipline: 'Obnovit disciplínu',
        deposit: 'Vklad',
        charge: 'Platba',
        reverse: 'Stornovat',
        createFeeType: 'Přidat typ členského příspěvku',
        editFeeType: 'Upravit typ členského příspěvku',
        deleteFeeType: 'Smazat typ členského příspěvku',
        updateMembershipFeeType: 'Upravit typ členského příspěvku',
        deleteMembershipFeeType: 'Smazat typ členského příspěvku',
        addRule: 'Přidat pravidlo',
        editRule: 'Upravit pravidlo',
        removeRule: 'Smazat pravidlo',
        publishYear: 'Vypsat kampaň',
        changeDeadline: 'Změnit uzávěrku',
        closeCampaign: 'Uzavřít kampaň',
        editSnapshot: 'Upravit skupinu',
        assignMember: 'Přiřadit člena',
        synchronizeNow: 'Synchronizovat',
        acknowledgeSyncConflict: 'Potvrdit konflikt',
        resolveSyncConflict: 'Vyřešit konflikt',
        resetSyncRecord: 'Resetovat synchronizaci',
    },

    dialogTitles: {
        selectCategoryPreset: 'Vybrat šablonu kategorií',
        publishEvent: 'Publikování akce',
        cancelEvent: 'Zrušení akce',
        registerForEvent: 'Přihlásit se na akci',
        unregisterFromEvent: 'Odhlásit se z akce',
        discoverOrisRegistrations: 'Načtení přihlášek z ORIS',
        editRegistration: 'Upravit přihlášku',
        excuseRegistration: 'Omluvit z akce',
        withdrawExcuse: 'Zrušit omluvenku',
        registrationDetail: 'Detail přihlášky',
        suspendMember: 'Ukončení členství',
        resumeMember: 'Reaktivace člena',
        sendMemberAccountActivation: 'Založení účtu',
        importEvent: 'Import akce z ORIS',
        syncAllUpcomingFromOris: 'Hromadná synchronizace z ORIS',
        createEvent: 'Nová akce',
        registerMember: 'Registrace nového člena',
        importFromOris: 'Synchronizace členů s ORIS',
    },

    bulkSync: {
        progress: 'Synchronizuji...',
        membersCompleted: 'Synchronizace členů z ORIS byla dokončena.',
        successCount: (n: number) => `${n} úspěšně synchronizováno`,
        failureCount: (n: number) => `${n} ${czechPlural(n, 'chyba', 'chyby', 'chyb')}`,
        failuresHeading: 'Chyby:',
        awaitingDecisionHeading: 'Čekají na rozhodnutí správce:',
        stoppedByFailureHeading: 'Zastaveno po opakovaných chybách, vyžaduje ruční zásah:',
        noResult: 'Synchronizace byla dokončena, ale server nevrátil její výsledek.',
    },

    syncOverview: {
        title: 'Synchronizace',
        tabAttempts: 'Všechny pokusy',
        tabAttention: 'Vyžaduje pozornost',
        tabSettings: 'Nastavení synchronizace',
        clubKey: {
            title: 'Klíč klubu ORIS',
            held: 'Klíč klubu je nastaven.',
            notHeld: 'Klíč klubu není nastaven.',
            replace: 'Nahradit klíč',
        },
        attentionEmpty: 'Nic nevyžaduje pozornost.',
        empty: 'Zatím nebyl zaznamenán žádný pokus o synchronizaci.',
        emptyFiltered: 'Žádný pokus neodpovídá zvoleným filtrům.',
        filters: {
            entityType: 'Druh entity',
            outcome: 'Výsledek',
            dateFrom: 'Datum od',
            dateTo: 'Datum do',
            all: 'Vše',
            includeUnchanged: 'Zobrazit i pokusy bez změny',
        },
        columns: {
            startedAt: 'Kdy',
            entity: 'Entita',
            entityType: 'Druh entity',
            trigger: 'Spouštěč',
            direction: 'Směr',
            outcome: 'Výsledek',
            failureReason: 'Důvod selhání',
            performedBy: 'Provedl',
            status: 'Stav',
            currentStatus: 'Aktuální stav',
            lastSuccessfulSyncAt: 'Poslední úspěšná synchronizace',
            failedAttempts: 'Selhaných pokusů',
        },
    },

    sync: {
        neverSynced: 'Nikdy synchronizováno',
        statusUnavailable: 'Stav synchronizace není dostupný',
        overlayTitle: 'Synchronizace',
        sectionLastSync: 'Poslední úspěšná synchronizace',
        sectionManagerDetails: 'Detaily správy',
        externalId: 'Externí ID',
        direction: 'Směr',
        directionInward: 'Do Klabisu',
        directionOutward: 'Ven z Klabisu',
        nextAttemptDueAt: 'Plánovaný další pokus',
        failedAttemptsSinceLastSuccess: 'Počet neúspěšných pokusů',
        divergenceHeading: 'Rozdílná pole',
        divergenceField: 'Pole',
        divergenceLocal: 'Lokální',
        divergenceExternal: 'Externí',
        divergenceBaseline: 'Výchozí',
        divergenceSide: 'Změněno',
        divergenceSideLocal: 'lokálně',
        divergenceSideExternal: 'externě',
        divergenceSideBoth: 'oboustranně',
        actionsHeading: 'Akce',
        historyHeading: 'Historie pokusů',
        historyEmpty: 'V rámci doby uchování nejsou zaznamenány žádné pokusy.',
    },

    orisImport: {
        dialogTitle: 'Importovat z ORIS',
        selectAll: 'Vybrat vše',
        selectedOf: (selected: number, total: number) => `Vybráno ${selected} z ${total} závodů`,
        showOnlySelected: 'Zobrazit jen vybrané',
        clearSelection: 'Zrušit výběr',
        shownOf: (shown: number, total: number) => `zobrazeno ${shown} z ${total}`,
        importSelected: (n: number) => `Importovat vybrané (${n})`,
        loadingMessage: 'Komunikuji s ORIS…',
        emptyHeading: 'Žádné závody k importu',
        emptyHint: 'Zkuste změnit oblast.',
        resultTitle: 'Výsledek importu',
        resultSummary: (success: number, total: number) => `Naimportováno ${success} z ${total}`,
        importFailed: 'Import se nezdařil. Zkuste to prosím znovu.',
        done: 'Hotovo',
        limitReachedHint: (limit: number) => `Můžete vybrat nejvýše ${limit} závodů.`,
    },

    fields: {
        seats: 'Počet míst (bez řidiče)',
        tags: 'Štítky',
        tagIds: 'Štítky',
        trainers: 'Trenéři',
        startDate: 'Datum začátku',
        endDate: 'Datum konce',
        legalGuardians: 'Zákonní zástupci',
        guardians: 'Zástupci',
        legalGuardianUserId: 'Zákonný zástupce',
        coordinators: 'Vedoucí',
        eventDate: 'Datum konání',
        registrationDeadline: 'Uzávěrka',
        deadlines: 'Uzávěrky přihlášek',
        cancellationReason: 'Důvod zrušení (volitelné)',
        category: 'Kategorie',
        categories: 'Kategorie',
        categoryFee: 'Startovné kategorie (volitelné)',
        location: 'Místo',
        memberInfo: 'Informace pro členy',
        name: 'Název',
        description: 'Popis',
        tagSource: 'Zdroj',
        tagObjectTypes: 'Lze přiřadit k',
        code: 'Kód',
        organizer: 'Pořadatel',
        websiteUrl: 'Webová stránka',
        firstName: 'Jméno',
        loginName: 'Přihlašovací číslo',
        lastName: 'Příjmení',
        email: 'E-mail',
        phone: 'Telefon',
        contact: 'Kontakt',
        birthDate: 'Datum narození',
        dateOfBirth: 'Datum narození',
        gender: 'Pohlaví',
        nationality: 'Státní příslušnost',
        birthNumber: 'Rodné číslo',
        registrationNumber: 'Registrační číslo',
        clubKey: 'Klíč klubu',
        chipNumber: 'Číslo čipu',
        bankAccountNumber: 'Číslo bankovního účtu',
        dietaryRestrictions: 'Stravovací omezení',
        drivingLicenseGroup: 'Řidičský průkaz',
        memberId: 'Člen',
        targetGroupId: 'Cílová skupina',
        memberIds: 'Členové',
        userId: 'Uživatel',
        trainerId: 'Trenér',
        minAge: 'Min. věk',
        maxAge: 'Max. věk',
        memberCount: 'Počet členů',
        minorCount: 'Počet nezletilých',
        ageRange: 'Věkové rozmezí',
        reason: 'Důvod zrušení (volitelné)',
        optionalReason: 'Důvod (volitelné)',
        delegatedAuthorities: 'Delegovaná oprávnění',
        color: 'Barva',
        sortOrder: 'Pořadí',
        eventTypeId: 'Typ závodu',
        disciplineIds: 'ORIS disciplíny',
        ranking: 'Žebříček',
        baseEntryFee: 'Startovné',
        transportMode: 'Doprava',
        busCapacity: 'Kapacita autobusu',
        busSubstitutes: 'Počet náhradníků',
        accommodationCapacity: 'Kapacita ubytování',
        accommodationSubstitutes: 'Počet náhradníků na ubytování',
        sharedAccommodationEnabled: 'Nabídnout společné ubytování',
        siUsage: 'Použití SI čipu',
        siRentalAllowed: 'Půjčení čipu povoleno',
        wantsToRentSi: 'Chci si půjčit čip',
        transportChoice: 'Chci využít společnou dopravu',
        offeredCarSeats: 'Počet nabízených míst v autě',
        accommodationChoice: 'Chci využít společné ubytování',
        internalNote: 'Interní poznámka',
        orisNote: 'Poznámka do ORIS',
        yearlyFee: 'Roční poplatek',
        typeIds: 'Typy členského příspěvku',
        votingDeadline: 'Uzávěrka výběru',
        year: 'Rok',
        membershipFeeGroupId: 'Typ členského příspěvku',
        groupStatus: 'Stav skupiny',
        ruleType: 'Typ pravidla',
        raceTypeId: 'Typ závodu',
        rules: 'Pravidla spoluúčasti',
        rankingShortName: 'Žebříček',
        percentage: 'Procento spoluúčasti (%)',
        percent: 'Procento (%)',
        fixedAmount: 'Fixní částka',
        source: 'Zdroj přiřazení',
    },

    finance: {
        reverseNotePlaceholder: 'Důvod storna...',
        memberAccountPageTitle: 'Finance',
        accountSwitcher: 'Zobrazit účet',
        balance: 'Zůstatek',
        transactionHistory: 'Historie transakcí',
        noTransactions: 'Žádné transakce',
        deposit: 'Vklad',
        charge: 'Platba',
        reverse: 'Stornovat',
        confirmReverse: 'Potvrdit storno',
        cancelReverse: 'Zrušit',
        reverseConfirmTitle: 'Stornovat transakci',
        reverseConfirmDescription: 'Storno vytvoří novou transakci opačného znamínka. Tuto akci nelze vrátit zpět.',
        date: 'Datum',
        type: 'Typ',
        amount: 'Částka',
        description: 'Popis',
        reversed: 'Stornováno',
        reversal: 'Storno',
        navigateToReversal: 'Zobrazit storno',
        navigateToOriginal: 'Zobrazit původní transakci',
        reversalDetailTitle: 'Storno transakce',
        originalDetailTitle: 'Původní transakce',
        typeDeposit: 'Vklad',
        typeCharge: 'Platba',
        filterDateFrom: 'Datum od',
        filterDateTo: 'Datum do',
        filterType: 'Typ',
        filterTypeAll: 'Vše',
        openMemberAccount: 'Účet',
        transactionDialogTitle: 'Vklad / Platba',
        tabDeposit: 'Vklad',
        tabCharge: 'Platba',
        openTransactionDialogAriaLabel: 'Provést finanční transakci',
        amountRequired: 'Částka *',
        accountInCzkOnly: 'Účet je veden v Kč.',
        note: 'Poznámka',
        notePlaceholder: 'Volitelná poznámka...',
        noOperationAllowed: 'Žádná operace není povolena',
        recordedBy: 'Zaznamenal',
    },

    enums: {
        participationState: {
            EXCUSED: 'omluven',
            PRESENT: 'přítomen',
            ABSENT: 'nepřítomen',
            ATTENDED_UNRECORDED: 'zúčastnil se',
        },
        tagSourceKind: {
            TRAINING_GROUP: 'Tréninková skupina',
        },
        tagObjectType: {
            EVENT: 'Akce',
            CALENDAR_ITEM: 'Kalendář',
        },
        syncTrigger: {
            SCHEDULED: 'Plánovaný',
            LOCAL_CHANGE: 'Lokální změna',
            MANUAL: 'Ruční',
        },
        syncDirection: {
            INWARD: 'Do Klabisu',
            OUTWARD: 'Ven z Klabisu',
        },
        syncOutcome: {
            SUCCESS: 'Úspěch',
            CONFLICT: 'Konflikt',
            FAILED: 'Selhalo',
            OUTAGE: 'Výpadek',
            RESET: 'Resetováno',
            SKIPPED: 'Přeskočeno',
        },
        syncEntityType: {
            events: 'Akce',
            disciplines: 'Disciplína',
            members: 'Člen',
            'event-registrations': 'Přihláška na akci',
        },
        eventStatus: eventStatusNames,
        memberStatus: {
            active: 'Aktivní',
            inactive: 'Neaktivní',
        },
        gender: {
            MALE: 'Muž',
            FEMALE: 'Žena',
        },
        deactivationReason: {
            ODHLASKA: 'Odhlášení',
            PRESTUP: 'Přestup',
            OTHER: 'Jiný důvod',
        },
        resolution: resolutionNames,
        transportMode: {
            NONE: 'Bez dopravy',
            CLUB_BUS: 'Společná',
            CARPOOL: 'Sdílená',
            COMBINED: 'Kombinovaná',
        },
        transportChoice: {
            NONE: 'Nechci využít',
            WANTS_TRANSPORT: 'Chci využít společnou dopravu',
            OFFERS_CAR: 'Nabízím volná místa v autě',
        },
        accommodationAllocationStatus: {
            PLACE: 'má místo',
            SUBSTITUTE: 'náhradník',
            NONE: 'již není kapacita pro ubytování',
        },
        transportAllocationStatus: {
            PLACE: 'má místo',
            SUBSTITUTE: 'náhradník',
            NONE: 'již není kapacita pro dopravu',
        },
        siUsage: {
            NOT_USED: 'Nepoužívá se',
            OPTIONAL: 'Volitelný',
            REQUIRED: 'Povinný',
        },
        feeGroupStatus: {
            EDITABLE: 'Editovatelná',
            FROZEN: 'Zmrazená',
        },
        coParticipationRuleType: {
            PERCENTAGE: 'Procento',
            FIXED_AMOUNT: 'Fixní částka',
        },
        feeMemberSource: {
            MEMBER_CHOICE: 'Vlastní volba',
            ADMIN_ASSIGNMENT: 'Přiřazeno adminem',
        },
        syncStatus: syncStatusNames,
        missingDataItem: {
            EMAIL: 'e-mail',
            PHONE: 'telefon',
            BIRTH_NUMBER: 'rodné číslo',
            GUARDIAN: 'zákonný zástupce',
            ADDRESS: 'adresa',
        }
    },

    moneyInput: {
        placeholder: 'např. 250 Kč',
        invalid: 'Neplatná částka. Zadejte ve tvaru např. 250 Kč.',
        tooManyDecimals: 'Nejvýše 2 desetinná místa.',
        negative: 'Částka nesmí být záporná.',
        notPositive: 'Částka musí být větší než 0.',
        czkOnly: 'Částka musí být v Kč.',
    },
    validation: {
        requiredField: 'Povinné pole',
        invalidEmail: 'Neplatný email',
        mustBeNumber: 'Musí být číslo',
        minValue: (min: number) => `Hodnota musí být alespoň ${min}`,
        maxValue: (max: number) => `Hodnota nesmí být větší než ${max}`,
        invalidFormat: 'Nespravny format',
        registrationNumberRequired: 'Registrační číslo je povinné',
        emailRequired: 'Email je povinný',
        emailInvalidFormat: 'Email má neplatný formát',
        passwordRequirements: 'Heslo nesplňuje všechny požadavky',
        passwordsMismatch: 'Hesla se neshodují',
    },

    errors: {
        invalidCredentials: 'Nesprávné registrační číslo nebo heslo',
        configurationError: 'Chyba konfigurace, kontaktujte administrátora',
        loadingMenu: 'Načítání menu...',
        noMenuItems: 'Žádné položky menu',
        failedLoadMenu: 'Nepodařilo se načíst menu',
        formValidationErrors: 'Chyby validace formuláře',
        formDataLoadError: 'Nepodařilo se načíst data formuláře',
        formUnavailable: 'Formulář není dostupný.',
        rateLimitedRetryAfter: 'Požadavek byl omezen. Zkuste to znovu za {seconds} sekund.',
        rateLimitedRetryLater: 'Požadavek byl omezen. Zkuste to prosím později.',
        requestFailed: 'Požadavek selhal.',
        loadDataFailed: 'Data se nepodařilo načíst.',
        unexpectedError: UNEXPECTED_ERROR_TEXT,
        notFound: NOT_FOUND_TEXT,
        savePermissionsFailed: 'Nepodařilo se uložit oprávnění. Zkuste to prosím znovu.',
        memberRegistrationUnavailable: 'Registrace nového člena není k dispozici.',
        importOrisConflict: 'Tato akce již byla importována.',
        importOrisFailed: 'Import akce se nezdařil. Zkuste to prosím znovu.',
        importOrisLoadFailed: 'Nepodařilo se načíst akce z ORIS.',
        importOrisNoEvents: 'Žádné akce k importu.',
    },

    orisRegions: {
        JIHOMORAVSKA: 'Jihomoravská',
        MORAVA: 'Žebříček Morava',
        CR: 'ČR',
    } as Record<string, string>,

    groupSearch: {
        searchMembers: 'Hledat člena skupiny',
        searchInvitations: 'Hledat v pozvánkách',
        placeholder: 'Hledat podle jména',
    },

    trainingGroupMembership: {
        searchTrainees: 'Hledat trenovaného člena',
        searchTraineesPlaceholder: 'Hledat podle jména',
        outsideAgeRange: 'Mimo věk',
        outsideAgeRangeTooltip: (age: number, minAge: number, maxAge: number) => `${age} let, skupina ${minAge}–${maxAge}`,
    },

    ui: {
        adminEditBadge: 'Admin — editace všech polí',
        optional: '(nepovinné)',
        unknownPropertyType: (name: string, type: string) => `${name}: neznámý typ HAL+FORMS property: '${type}'`,
        weekdays: ['Pondělí', 'Úterý', 'Středa', 'Čtvrtek', 'Pátek', 'Sobota', 'Neděle'],
        searchAndAdd: 'Vyhledat a přidat...',
        noGroupMembers: 'Skupina nemá žádné členy.',
        noOwnGroups: 'Nejste členem žádné skupiny.',
        noOwnTrainingGroups: 'Nejste členem žádné tréninkové skupiny.',
        closeDialog: 'Zavřít dialog',
        closeNotification: 'Zavřít oznámení',
        closeAlert: 'Zavřít upozornění',
        loadingIndicator: 'Načítání',
        error: 'Chyba',
        enableAdminMode: 'Zapnout admin mód',
        disableAdminMode: 'Vypnout admin mód',
        guardianContact: (guardianName?: string) =>
            guardianName ? `kontakt zákonného zástupce (${guardianName})` : 'kontakt zákonného zástupce',
        hide: 'Skrýt',
        reveal: 'Zobrazit',
        currentDeadline: 'aktuální',
        deadlineOrdinal: (n: number) => `${n}. termín:`,
        deadlineOrdinalShort: (n: number) => `${n}. termín`,
        notProvided: 'neuvedeno',
        unlimited: 'bez omezení',
        busCapacitySummary: (capacity: number) => `${capacity} ${czechPlural(capacity, 'místo', 'místa', 'míst')}`,
        accommodationCapacitySummary: (capacity: number) => `${capacity} ${czechPlural(capacity, 'lůžko', 'lůžka', 'lůžek')}`,
        accommodationSubstitutesSummary: (count: number) => `${count} ${czechPlural(count, 'náhradník', 'náhradníci', 'náhradníků')}`,
        busSubstitutesSummary: (count: number) => `${count} ${czechPlural(count, 'náhradník', 'náhradníci', 'náhradníků')}`,
        yes: 'Ano',
        no: 'Ne',
        sharedTransportStatus: (status: SharedServiceStatus) => sharedServiceStatus('Doprava', status),
        rentSi: 'půjčit',
        substituteMark: '(náhradník)',
        accommodationSubstitutesHeading: 'Náhradníci',
        transportPeopleCount: (count: number) => `Počet osob: ${count}`,
        rollCallPresence: (name: string) => `Přítomen: ${name}`,
        sharedAccommodationStatus: (status: SharedServiceStatus) => sharedServiceStatus('Ubytování', status),
        form: 'Formulář',
        showRawJson: 'Zobrazit zdrojový JSON',
        completeJson: 'Úplná JSON data položky',
        availableActions: 'Dostupné odkazy',
        availableForms: 'Dostupné formuláře',
        collectionEmpty: 'Kolekce je prázdná',
        viewFullJson: 'Zobrazit celý JSON',
        loadingFormData: 'Načítání dat formuláře...',
        loading: 'Načítání...',
        navigation: 'Navigace',
        appName: 'Klabis Club Manager',
        appShortName: 'Klabis',
        appVersion: 'Verze 1.0.0',
        showMemberDetails: 'Zobrazit detail člena',
        noLegalGuardianGroups: 'Zatím neexistuje žádná skupina zákonných zástupců.',
        noMinorsInGroup: 'Skupina nemá žádné nezletilé.',
        noLegalGuardians: 'Bez zákonného zástupce',
        registrationMinorContactHint: 'Vlastní e-mail a telefon nezletilého jsou volitelné.',
        registrationGuardiansRequiredHint: 'Nezletilý člen musí mít alespoň jednoho zákonného zástupce.',
        registrationTakeoverHint: 'Pokud se dosavadní zákonný zástupce stává členem, vyberte ho; údaje se předvyplní z jeho profilu.',
        legalGuardianPickExisting: 'Vybrat existujícího zástupce',
        legalGuardianCreateNew: 'Založit nového zástupce',
        optionSearch: 'Hledat podle jména',
        clearSelection: 'Zrušit výběr',
        selectOption: 'Vyberte možnost',
        legalGuardianGroupMerged: 'Skupina byla sloučena s existující skupinou se stejnými zástupci.',
        switchToDark: 'Přepnout do tmavého režimu',
        switchToLight: 'Přepnout do světlého režimu',
        themeGroup: 'Vzhled',
        navMore: 'Více',
        themeDark: 'Tmavý',
        themeLight: 'Světlý',
        menuLoadError: 'Chyba při načítání menu',
        noMenuAvailable: 'Žádné položky menu nejsou dostupné',
        navAdminSection: 'Administrace',
        calendarSubtitle: 'Kalendář akcí a důležitých dat',
        prevMonth: 'Předchozí měsíc',
        nextMonth: 'Následující měsíc',
        mySchedule: 'Můj rozvrh',
        myGroups: 'Moje skupiny',
        otherItems: 'Ostatní',
        emailSent: 'Email byl odeslán',
        emailSentDescription: 'Pokud je váš účet stále čekající na aktivaci, obdržíte email s odkazem pro nastavení hesla. Zkontrolujte prosím svou schránku.',
        requestNewTokenTitle: 'Požádat o nový token',
        requestNewTokenDescription: 'Zadejte své registrační číslo a email. Odkaz pro nastavení hesla přijde pouze tehdy, pokud zadaný email odpovídá emailu vedenému v Klabisu u vás nebo u vašeho zákonného zástupce.',
        passwordSetSuccess: 'Heslo úspěšně nastaveno',
        passwordSetSuccessDescription: 'Váš účet byl aktivován. Nyní budete přesměrováni na přihlašovací stránku.',
        permissionsDescription: 'Oprávnění určují, ke kterým funkcím aplikace má uživatel přístup. Změny se projeví okamžitě.',
        permissionsSaved: 'Oprávnění uložena',
        savedSuccessfully: 'Úspěšně uloženo',
        disciplineActive: 'Aktivní',
        disciplineArchived: 'Archivovaná',
        notAssigned: 'Není přiřazen',
    },

    attendanceOverview: {
        year: 'Rok',
        eventType: 'Typ akce',
        trainingGroup: 'Tréninková skupina',
        allEventTypes: 'Všechny typy akcí',
        allTrainingGroups: 'Všechny skupiny',
        attended: 'Účast',
        excused: 'Omluveno',
        absent: 'Absence',
    },
    tables: {
        state: 'Stav',
        empty: 'Žádná data',
        caption: 'Tabulka dat',
        loading: 'Načítání dat tabulky...',
        resetSort: 'Resetovat řazení',
        siCard: 'SI čip',
        note: 'Poznámka',
        participationState: 'Stav účasti',
        id: 'ID',
        data: 'Údaje',
        actions: 'Akce',
        attribute: 'Atribut',
        value: 'Hodnota',
        items: 'Položky',
        details: 'Detaily',
        status: 'Status',
        date: 'Datum',
        registeredAt: 'Datum přihlášení',
        joinedAt: 'Datum vstupu',
        web: 'Web',
        registrationDeadline: 'Uzávěrka',
        coordinator: 'Vedoucí',
        identityCardNumber: 'Číslo OP',
        identityCardValidityDate: 'Platnost OP',
        dateOfBirth: 'Datum narození',
        address: 'Adresa',
        eventType: 'Typ',
        sync: 'Synchronizace',
    },

    groupDelegation: {
        ownersMayPrefix: 'Správci skupiny (i budoucí) mohou:',
        ownersGainNothing: 'Správci skupiny nad členy nezískávají žádná oprávnění.',
        invitationGrantsPrefix: 'Přijetím pozvánky získají správci skupiny (současní i budoucí) nad vámi oprávnění:',
        invitedBy: 'Pozval(a):',
        invitationOwners: 'Správci skupiny:',
        invitationGrantsNothing: 'Přijetím pozvánky nezískají správci skupiny nad vámi žádná oprávnění.',
        fixedAtCreation: 'Nelze měnit po vytvoření skupiny.',
        noneDelegated: 'Žádná',
        membersMayInvite: 'Členové skupiny smí zvát další.',
    },

    sections: {
        basicInfo: 'Základní informace',
        members: 'Členové',
        membersList: 'Seznam členů',
        events: 'Akce',
        eventInfo: 'INFORMACE O AKCI',
        ownRegistration: 'MOJE PŘIHLÁŠKA',
        memberInfo: 'Informace pro členy',
        registrations: 'Přihlášky',
        deadlines: 'UZÁVĚRKY PŘIHLÁŠEK',
        accommodationList: 'Seznam pro ubytování',
        rollCall: 'Prezenčka',
        registeredList: 'Seznam přihlášených',
        transportList: 'Seznam na dopravu',
        transportSubstitutes: 'Náhradníci',
        transportBus: 'Autobus',
        transportNotSeated: 'Zatím neusazeni',
        transportCar: (driverName: string) => `Auto: ${driverName}`,
        sharedServices: 'SPOLEČNÉ SLUŽBY',
        siPolicy: 'Čipy SI',
        personalInfo: 'OSOBNÍ ÚDAJE',
        contact: 'KONTAKT',
        address: 'ADRESA',
        supplementary: 'DOPLŇKOVÉ INFORMACE',
        documentsAndLicenses: 'DOKLADY A LICENCE',
        deactivation: 'DEAKTIVACE',
        groups: 'Skupiny',
        groupsList: 'Moje skupiny',
        groupOwners: 'SPRÁVCI',
        groupMembers: 'ČLENOVÉ',
        pendingInvitations: 'ČEKAJÍCÍ POZVÁNKY',
        trainingGroupsList: 'Tréninkové skupiny',
        trainingGroupMembers: 'ČLENOVÉ',
        trainingGroupTrainers: 'TRENÉŘI',
        trainingGroup: 'TRÉNINKOVÁ SKUPINA',
        legalGuardianGroups: 'Zákonní zástupci',
        legalGuardians: 'ZÁKONNÍ ZÁSTUPCI',
        legalGuardianTakeover: 'PŘEVZETÍ ZÁKONNÉHO ZÁSTUPCE',
        legalGuardianGroupMinors: 'NEZLETILÍ',
        categoryPresetsList: 'Šablony kategorií',
        presetsListHeading: 'Seznam šablon',
        eventTypesList: 'Typy akcí',
        eventTypesListHeading: 'Seznam typů akcí',
        disciplinesListHeading: 'Seznam disciplín',
        eventBasicInfo: 'Základní údaje',
        eventDeadlines: 'Uzávěrky přihlášek',
        eventCategories: 'Kategorie',
        eventTransportAndAccommodation: 'Doprava a ubytování',
        memberDetail: 'Detail člena',
        membershipFeeType: 'Typ členského příspěvku',
        membershipFeeTypesList: 'Katalog typů členského příspěvku',
        membershipFeeGroups: 'Skupiny',
        membershipFeeGroupMembers: 'ČLENOVÉ',
        feeSelectionCampaignsList: 'Kampaně volby členského příspěvku',
        activeCampaign: 'Aktivní kampaň',
        pastCampaigns: 'Minulé kampaně',
        coParticipationRules: 'PRAVIDLA SPOLUÚČASTI',
    },

    notifications: {
        pageTitle: 'Notifikace',
        unread: 'Nepřečtené',
        unreadCount: 'nepřečtené',
        markAllRead: 'Označit vše jako přečtené',
        feedEmpty: 'Nemáte žádné notifikace.',
        feedEmptyForCategory: 'Nemáte žádné notifikace této kategorie.',
        feedEmptyUnread: 'Nemáte žádné nepřečtené notifikace.',
        feedEmptyUnreadForCategory: 'Nemáte žádné nepřečtené notifikace této kategorie.',
        unreadOnly: 'Jen nepřečtené',
        categoryFilter: 'Kategorie',
        categoryFilterAll: 'Vše',
        loadMore: 'Načíst další',
        shownCount: (shown: number, total: number) => `Zobrazeno ${shown} z ${total}`,
        devicesHeading: 'Zařízení s povolenými notifikacemi',
        noDevices: 'Zatím nemáte povolené notifikace na žádném zařízení.',
        currentDevice: 'Toto zařízení',
        enabledAt: 'Povoleno',
        enable: 'Povolit notifikace',
        enableOnThisDevice: 'Zapnout notifikace na tomto zařízení',
        disableOnThisDevice: 'Vypnout notifikace na tomto zařízení',
        disableFailed: 'Notifikace se nepodařilo vypnout. Zkuste to prosím znovu.',
        removeDevice: 'Odebrat',
        removeFailed: 'Zařízení se nepodařilo odebrat. Zkuste to prosím znovu.',
        enableFailed: 'Notifikace se nepodařilo zapnout. Zkuste to prosím znovu.',
        sendTest: 'Poslat testovací notifikaci',
        sendTestSuccess: 'Testovací notifikace byla odeslána.',
        sendTestFailed: 'Testovací notifikaci se nepodařilo odeslat. Zkuste to prosím znovu.',
        stateUnsupported: 'Tento prohlížeč nepodporuje push notifikace.',
        stateIosNeedsInstall: 'Na iPhonu a iPadu fungují notifikace jen u aplikace přidané na plochu. Otevřete v Safari nabídku Sdílet, zvolte „Přidat na plochu“ a aplikaci spusťte z plochy.',
        stateDenied: 'Notifikace jsou v tomto prohlížeči zablokované. Povolte je v nastavení prohlížeče u oprávnění webu a stránku načtěte znovu.',
        stateOff: 'Notifikace na tomto zařízení jsou vypnuté.',
        stateOn: 'Notifikace na tomto zařízení jsou zapnuté.',
        settingsLink: 'Nastavení notifikací',
        preferencesHeading: 'Kdy chcete být upozorněni',
        categoryColumn: 'Kategorie',
        channelPush: 'Push',
        channelEmail: 'E-mail',
        managedByGuardiansNote: 'Nastavení notifikací za vás spravují vaši zákonní zástupci.',
        preferencesSaved: 'Nastavení notifikací bylo uloženo.',
        preferencesSaveFailed: 'Nastavení notifikací se nepodařilo uložit. Zkuste to prosím znovu.',
    },

    dashboard: {
        viewAndEditProfile: 'Zobrazit a upravit profil',
        welcome: 'Vítejte v Klabis',
        subtitle: 'Moderní systém pro správu členského klubu',
        activeMembers: 'Aktivních členů',
        upcomingEvents: 'Nadcházející akce',
        groups: 'Skupiny a týmy',
        systemStatus: 'Systémový status',
        online: 'Online',
        myProfile: 'Můj profil',
        myEvents: 'Moje nadcházející akce',
        openSection: 'Otevřít',
        noUpcomingEvents: 'Žádné nadcházející akce',
        showAll: 'Zobrazit všechny',
        browseClubEvents: 'Prohlédnout nadcházející akce klubu',
        eventsPanelTitle: 'Akce',
        eventsPanelSubtitle: 'Všechny nadcházející akce',
        upcomingDeadlinesTitle: 'Končící přihlášky tento týden',
        deadlinePrefix: 'Uzávěrka:',
        registerForEvent: 'Přihlásit se',
        showAllDeadlines: 'Zobrazit všechny s končící uzávěrkou',
    },

    permissions: {
        'MEMBERS:MANAGE': {label: 'Správa členů', description: 'Registrace, úprava a mazání členů'},
        'MEMBERS:PERMISSIONS': {label: 'Správa oprávnění', description: 'Přidělování a odebírání oprávnění uživatelům'},
        'MEMBERS:EDIT_PROFILE': {label: 'Úprava údajů člena', description: 'Zobrazení a úprava údajů konkrétního člena kromě údajů vyhrazených správě'},
        'MEMBERS:SELECT_MEMBERSHIP_FEE_TYPE': {label: 'Volba členského příspěvku', description: 'Volba typu členského příspěvku člena na další rok'},
        'MEMBERS:VIEW_PROFILE': {label: 'Zobrazení údajů člena', description: 'Zobrazení osobních údajů člena'},
        'EVENTS:MANAGE': {label: 'Správa akcí', description: 'Vytváření a úprava akcí'},
        'CALENDAR:MANAGE': {label: 'Správa kalendáře', description: 'Vytváření a úprava kalendářních událostí'},
        'GROUPS:TRAINING': {label: 'Správa tréninkových skupin', description: 'Umožňuje vytvářet a spravovat tréninkové skupiny a jejich členy.'},
        'GROUPS:INVITATIONS': {label: 'Zvaní do skupiny', description: 'Pozvání dalších členů do skupiny a zrušení pozvánek, které člen sám odeslal'},
        'EVENTS:REGISTER_MEMBER': {label: 'Správa přihlášek člena', description: 'Přihlašování, úprava a odhlašování člena z akcí'},
        'FINANCE:VIEW': {label: 'Zobrazení financí člena', description: 'Zobrazení zůstatku a historie transakcí finančního účtu konkrétního člena'},
        'NOTIFICATIONS:MANAGE_SETTINGS': {label: 'Nastavení notifikací člena', description: 'Změna nastavení notifikací konkrétního člena'},
        'FINANCE:MANAGE': {label: 'Správa financí', description: 'Vklady, platby a storno transakcí na účtech členů a správa členských příspěvků'},
        'TAGS:ASSIGN': {label: 'Přiřazování štítků', description: 'Umožňuje přiřazovat libovolné štítky k akcím a položkám kalendáře'},
        'SYNC:MANAGE': {label: 'Správa synchronizace', description: 'Řešení konfliktů a řízení synchronizace s externími systémy'},
    },

    links: {
        event: 'Akce',
        showEvent: 'Zobrazit akci',
        trainingGroup: 'Tréninková skupina',
        legalGuardians: 'Zákonní zástupci',
        newRegistration: 'Přihlásit se',
    },

    events: {
        offersCar: 'nabízí auto',
        missingInOris: 'V ORISu nenalezena',
        tabs: {
            registrations: 'Přihlášky',
            transport: 'Doprava',
            accommodation: 'Ubytování',
        },
        transportTab: {
            bus: 'Autobus',
            noBusMembers: 'Zatím nikdo není v autobuse.',
            unplaced: 'Bez místa',
            cars: 'Auta',
            noCars: 'Zatím nikdo nenabídl auto.',
            driver: 'Řidič',
            carSeats: (seats: number, free: number) => `${free} z ${seats} volných míst`,
            noPassengers: 'Zatím žádní spolujezdci.',
            seats: (count: number, capacity: number | undefined) =>
                capacity === undefined
                    ? `Zájemců o dopravu: ${count}`
                    : `Doprava: ${count} z ${placesOf(capacity)}`,
            free: (free: number) => `Volná místa: ${free}`,
            missing: (missing: number) =>
                `chybí ${missing} ${czechPlural(missing, 'místo', 'místa', 'míst')}`,
            status: {
                inCarOf: 'auto:',
                notSeated: 'zatím neusazen',
                busPlace: 'autobus',
                busSubstitute: 'náhradník do autobusu',
            },
        },
        accommodationTab: {
            noMembers: 'Zatím nikdo nechce využít ubytování.',
            placed: 'Ubytovaní',
            unplaced: 'Náhradníci a bez místa',
            beds: (count: number, capacity: number | undefined) =>
                capacity === undefined
                    ? `Zájemců o ubytování: ${count}`
                    : `Ubytování: ${count} z ${placesOf(capacity)}`,
            free: (free: number) => `Volná místa: ${free}`,
            missing: (missing: number) =>
                `chybí ${missing} ${czechPlural(missing, 'místo', 'místa', 'míst')}`,
            status: {
                substitute: 'náhradník',
                none: 'již není kapacita pro ubytování',
            },
        },
        excused: 'omluven',
        excuseReason: 'Důvod omluvy',
        registrationManagement: {
            title: 'Správa přihlášek',
            searchPlaceholder: 'Hledat podle jména...',
            searchLabel: 'Hledat člena',
            groupFilter: 'Skupiny',
            allGroups: 'Všechny skupiny',
            registeredOnly: 'Pouze přihlášení',
            selectRow: (name: string) => `Vybrat ${name}`,
            registeredRow: (name: string) => `${name} je přihlášen`,
            siCardNumber: 'SI čip',
            category: 'Kategorie',
            rentSi: 'Půjčit čip',
            sharedTransport: 'Doprava',
            sharedTransportCheckbox: 'Chci využít společnou dopravu',
            sharedAccommodation: 'Ubytování',
            internalNote: 'Interní poznámka',
            orisNote: 'Poznámka do ORIS',
            markUnregister: 'Odhlásit',
            undoUnregister: 'Zrušit odhlášení',
            markedForUnregister: 'Bude odhlášen(a)',
            reason: 'Důvod odhlášení',
            reasonRequired: 'Zadejte důvod odhlášení',
            missingTarget: 'Akci nelze provést',
            save: 'Uložit',
            saving: 'Ukládám...',
            noChanges: 'Žádné změny k uložení',
            savedCount: (count: number) => `Uloženo změn: ${count}`,
            failedCount: (count: number) => `Neuloženo řádků: ${count}`,
            empty: 'Nejsou žádní členové ke správě přihlášek.',
            blockedReasons: {
                MEMBERSHIP_FEE_SELECTION_MISSED: 'Člen nemá vybraný členský příspěvek',
            } as Record<string, string>,
            blockedReasonUnknown: 'Přihlášení člena není možné',
        },
        registrationModal: {
            siChip: 'SI čip',
            siChipHelperPrefilled: 'Předvyplněno z vašeho profilu · 4–8 číslic',
            siChipHelper: '4–8 číslic',
            siChipRequired: 'Zadejte SI čip',
            siChipRequiredUnlessRenting: 'Zadejte SI čip, nebo zaškrtněte, že si čip chcete půjčit',
            rentSi: 'Chci si půjčit čip',
            siChipInvalidFormat: 'Zadejte 4–8 číslic',
            category: 'Kategorie',
            categoryRequired: 'Vyberte kategorii',
            transportHint: {
                PLACE: (freePlaces: number) => `${czechPlural(freePlaces, 'Volné místo', 'Volná místa', 'Volných míst')}: ${freePlaces}`,
                SUBSTITUTE: 'Kapacita je naplněna, budete náhradník',
                SUBSTITUTE_COMBINED: 'Kapacita autobusu je naplněna, budete náhradník do autobusu, pokud si nevyberete místo v autě',
                NONE: 'již není kapacita pro dopravu',
                carFreeSeats: (freeSeats: number) =>
                    `V autech ${czechPlural(freeSeats, 'je volné', 'jsou volná', 'je volných')} ${freeSeats} ${czechPlural(freeSeats, 'místo', 'místa', 'míst')}. Auto si vyberete na záložce Doprava po přihlášení.`,
            },
            accommodationHint: {
                PLACE: (freePlaces: number) => `Zbývá ${freePlaces} ${czechPlural(freePlaces, 'lůžko', 'lůžka', 'lůžek')}`,
                SUBSTITUTE: 'Kapacita je plná, budete náhradník',
                NONE: 'Již není kapacita pro ubytování',
            },
            offeredCarSeatsRequired: 'Auto musí nabízet alespoň 1 místo',
            offeredCarReadOnly: 'Nabízí auto',
            savedWithTemplate: (what: string) => `${what} — úspěšně uloženo`,
            selectCategoryPlaceholder: 'Vyberte možnost',
            deadlinePrefix: (date: string) => `Přihlášky do ${date}`,
            deadlinePassedWarning: 'Uzávěrka přihlášek už uplynula',
            confirmNew: 'Potvrdit přihlášku',
            confirmEdit: 'Uložit změny',
            prefillLoadError: 'Nepodařilo se načíst výchozí údaje přihlášky.',
            noRegistrationAffordance: 'Formulář se nepodařilo načíst – přihlášky pravděpodobně nejsou otevřené.',
        },
    },

    eventsFilter: {
        search: 'Hledat',
        searchPlaceholder: 'Hledat podle názvu nebo místa...',
        timeWindowLabel: 'Zobrazit',
        budouci: 'Budoucí',
        probehle: 'Proběhlé',
        vse: 'Vše',
        mojePřihlaskyLabel: 'Moje přihlášky',
        emptyState: 'Žádné akce neodpovídají zadaným filtrům.',
        eventTypeSelectPlaceholder: '— bez filtru —',
        eventTypeFilter: 'Typ akce',
        eventTypeAll: 'Vše',
        eventsFilterYear: 'Rok',
        coordinator: 'Vedoucí',
        coordinatorAll: '—',
        tag: 'Doporučeno pro',
        tagAll: '—',
        noYear: '—',
        timeWindowDisabledTooltip: 'Není k dispozici pro jiný než aktuální rok',
    },

    membersFilter: {
        search: 'Hledat člena',
        searchPlaceholder: 'Hledat podle jména nebo registračního čísla',
        statusLabel: 'Stav členství',
        statusActive: 'Aktivní',
        statusInactive: 'Neaktivní',
        statusAll: 'Vše',
        emptyState: 'Žádní členové neodpovídají zadaným filtrům.',
        incompleteOnly: 'Jen neúplní',
        incompleteBadge: 'Neúplné údaje',
    },

    suspensionWarning: {
        title: 'Varování: Správce skupin',
        description: 'Člen je posledním správcem následujících skupin. Před ukončením členství je nutné určit nástupce nebo skupiny rozpustit.',
        designateSuccessor: 'Určit nástupce',
        dissolveGroup: 'Rozpustit skupinu',
        trainingGroupNote: 'U tréninkové skupiny je nutné určit nástupce.',
        groupTypeTrainingGroup: 'Tréninková skupina',
        groupTypeLegalGuardianGroup: 'Skupina zákonných zástupců',
        groupTypeFreeGroup: 'Volná skupina',
        resolved: 'Vyřešeno',
        finishSuspension: 'Ukončit členství',
        loadingGroup: 'Načítám skupinu…',
        groupLoadFailed: 'Skupinu se nepodařilo načíst.',
        contactTrainingGroupAdmin: 'Nástupce může určit pouze správce tréninkových skupin. Obraťte se na něj.',
        contactFreeGroupAdmin: 'Tuto skupinu nelze z tohoto místa spravovat. Obraťte se na správce skupiny nebo správce klubu.',
        suspendWholeGroup: 'Pozastavit celou skupinu',
        suspendWholeGroupConfirmTitle: 'Pozastavit celou skupinu?',
        suspendWholeGroupConfirmText: 'Společně s členem budou pozastaveni také všichni nezletilí členové skupiny:',
        suspendWholeGroupGuardian: 'Zákonný zástupce',
        suspendWholeGroupMinors: 'Nezletilí',
        suspendWholeGroupConfirm: 'Pozastavit skupinu',
        suspendWholeGroupMarked: 'Skupina bude pozastavena společně s členem',
        suspendWholeGroupCancel: 'Zrušit',
        dependentMembersTitle: 'Pozastavení nelze dokončit kvůli členům skupiny',
        dependentMembersDescription: 'Následující členové skupiny brání pozastavení. Vyřešte to jinde, nebo pozastavení celé skupiny zrušte, a zkuste to znovu.',
        dependentDebt: 'záporný zůstatek',
        dependentLastOwner: 'poslední správce skupiny',
        suspendFormGuardianNote: 'Je-li člen zákonným zástupcem nezletilého, který má i jiného zástupce, bude ze zástupců odebrán.',
        dissolveConfirmation: (groupName: string) => `Opravdu chcete rozpustit skupinu „${groupName}“? Skupina i její členství budou odstraněny.`,
    },

    negativeBalanceWarning: {
        title: 'Záporný zůstatek',
        description: 'Pro ukončení členství musí být zůstatek nezáporný. Nejprve doplňte prostředky na účtu člena.',
        currentBalance: 'Aktuální zůstatek',
        openAccount: 'Otevřít účet',
        close: 'Zavřít',
    },

    changePassword: {
        sectionButtonLabel: 'Změnit heslo',
        dialogTitle: 'Změna hesla',
        currentPasswordLabel: 'Aktuální heslo',
        newPasswordLabel: 'Nové heslo',
        confirmPasswordLabel: 'Potvrzení nového hesla',
        submitButton: 'Změnit heslo',
    },

    accountActivation: {
        confirm: 'Na vlastní e-mail člena bude odeslán aktivační odkaz, přes který si vytvoří přístup do aplikace.',
        sent: 'Aktivační odkaz byl odeslán na e-mail člena.',
    },
    memberCompleteness: {
        missingDataWarning: (items: string) => `Chybí: ${items}`,
    },

    login: {
        subtitle: 'Přihlaste se ke svému účtu',
        registrationNumberPlaceholder: 'např. 12345',
        password: 'Heslo',
        submit: 'Přihlásit se',
    },

    memberDetail: {
        street: 'Ulice',
        city: 'Město',
        postalCode: 'PSČ',
        country: 'Stát',
        identityCard: 'Občanský průkaz',
        identityCardValidUntil: (date: string) => `(platný do ${date})`,
        medicalCourse: 'Zdravotní kurz',
        courseCompletionDate: 'Datum absolvování kurzu',
        validUntil: (date: string) => `platný do ${date}`,
        trainer: 'Trenér',
        referee: 'Rozhodčí',
        trainerLicense: 'Trenérská licence',
        refereeLicense: 'Rozhodcovská licence',
        licenseLevel: 'Stupeň',
        validity: 'Platnost',
        licenseValidUntil: (date: string) => `platná do ${date}`,
        suspensionReason: 'Důvod',
        suspendedBy: 'Deaktivoval/a',
        bankAccountHint: 'Pro proplácení cestovních nákladů a dalších výdajů spojených s klubem',
    },

    membershipFees: {
        percentageRuleOption: 'Procentuální (% ze startovného)',
        rankingCode: 'Zkratka žebříčku',
        rulesSubtitle: 'Příplatky ke startovnému na závodech',
        noRules: 'Žádná pravidla spoluúčasti',
        addRuleMore: 'Přidat pravidlo…',
        noGroups: 'Žádné skupiny.',
        openGroupDetail: 'Otevřít detail skupiny',
        noPastCampaigns: 'Žádné minulé kampaně.',
        openCampaignDetail: 'Otevřít detail kampaně',
        noFeeTypes: 'Žádné typy členských příspěvků.',
        openDetail: 'Otevřít detail',
        feeTypeName: 'Název typu příspěvku',
        noGroupMembers: 'Žádní členové ve skupině.',
    },

    memberFee: {
        perYear: (amount: string) => `${amount} / rok`,
        feesInCzkOnly: 'Příspěvky jsou v Kč.',
        choicePageTitle: (year: number) => `Výběr typu členského příspěvku pro rok ${year}`,
        sectionTitle: 'ČLENSKÝ PŘÍSPĚVEK',
        currentTier: 'Aktuální typ členského příspěvku',
        deadlineExpired: 'Uzávěrka výběru již uplynula',
        chooseTier: 'Zvolit typ členského příspěvku',
        changeTier: 'Změnit typ členského příspěvku',
        cancelChoice: 'Zrušit volbu',
        optionsUnavailable: 'Nabídku typů příspěvku se nepodařilo načíst.',
        choiceLockedInfo: 'Volba je uzamčena.',
        votingOpenChoiceExists: 'Máte zvolen typ členského příspěvku. Volbu je možné změnit.',
        votingOpenNoChoice: 'Probíhá volba typu členského příspěvku. Zvolte si svůj typ.',
        pageTitle: 'Členské příspěvky',
        historyTitle: 'Historie příspěvků',
        historyYear: 'Rok',
        historyLevel: 'Typ příspěvku',
        historyFee: 'Cena',
        historySource: 'Způsob přiřazení',
        noHistory: 'Zatím nemáte žádnou historii členských příspěvků.',
    },

    timeTravel: {
        resetTitle: 'Reset času',
        resetConfirm: 'Vše, co bylo od začátku cestování v čase vytvořeno, změněno nebo smazáno, bude ztraceno. Aplikace se vrátí do reálného času a k původním datům.',
        resetConfirmButton: 'Resetovat',
    },

    calendarFeed: {
        button: 'Zpřístupnit kalendář',
        dialogTitle: 'Zpřístupnit kalendář',
        intro: 'Odebírejte své akce v externím kalendáři.',
        createButton: 'Vytvořit odkaz pro kalendář',
        regenerateButton: 'Vytvořit nový odkaz',
        copyButton: 'Kopírovat',
        copiedButton: 'Zkopírováno',
        generatedAt: 'Odkaz vytvořen',
        confirmRegenerateTitle: 'Vytvořit nový odkaz?',
        confirmRegenerateMessage: 'Předchozí odkaz přestane fungovat. Všechna zařízení, která ho používají, se přestanou synchronizovat, dokud nezadáte nový odkaz.',
        confirmRegenerateAction: 'Vytvořit nový',
        fullUrlLabel: 'Odkaz na kalendář',
        fullUrlNote: 'Tento odkaz uvidíte pouze nyní. Uložte ho nebo přidejte do svého kalendáře. Pokud ho ztratíte, vytvořte nový odkaz.',
        maskedUrlLabel: 'Odkaz na kalendář (zamaskovaný)',
        helpTitle: 'Jak přidat do kalendáře',
        helpText: 'Přidejte tento odkaz do svého kalendáře — Google Calendar, Apple Calendar nebo Outlook. Kalendář se automaticky aktualizuje, jak budete přihlašovat nebo odhlašovat akce, nebo když vám organizátor přidá či odebere roli koordinátora.',
        helpMyScheduleNote: 'Kalendář obsahuje stejné akce jako filtr „Můj rozvrh" v aplikaci — akce, kde máte aktivní přihlášku nebo jste koordinátorem.',
        helpGoogle: 'Google Calendar: Jiné kalendáře → Přidat URL',
        helpApple: 'Apple Calendar: Soubor → Nový odběr kalendáře',
        helpOutlook: 'Outlook: Přidat kalendář → Odebírat z webu',
    },
    eventForm: {
        fields: {
            name: 'Název akce',
            eventDate: 'Datum konání',
            organizer: 'Pořadatel (kód)',
            location: 'Místo',
            websiteUrl: 'Web',
            eventTypeId: 'Typ akce',
            baseEntryFee: 'Základní startovné',
            coordinators: 'Vedoucí akce',
        },
        draftNotice: 'Akce se vytvoří jako Koncept; publikovat ji lze až z detailu.',
        createSubmit: 'Vytvořit akci',
        requiredHint: '* povinné pole',
        deadline: (ordinal: number) => `${ordinal}. termín`,
        categoryColumn: 'Kategorie',
        categoryFeeColumn: 'Vlastní startovné',
        categoryFeePlaceholder: 'základní',
        addCategory: 'Přidat kategorii',
        removeCategory: 'Odebrat kategorii',
        combinedTransportShort: 'Kombin.',
        selectPlaceholder: 'Vyberte možnost',
        editSubtitle: (status: string) => `Úprava akce · ${status}`,
        orisBadge: 'Importováno z ORIS',
        orisMarker: 'ORIS',
        orisCategoriesNote: 'Seznam a názvy kategorií pochází z ORIS; vlastní startovné a ručně přidané kategorie se nesynchronizují.',
        orisSyncNote: 'Změna pole označeného „ORIS“ pozastaví synchronizaci, dokud správce nerozhodne.',
        removedCategoriesWarning: (count: number) => {
            const registrations = count === 1 ? `zůstane ${count} přihláška`
                : count < 5 ? `zůstanou ${count} přihlášky` : `zůstane ${count} přihlášek`;
            return `Odebráním kategorie ${registrations} bez kategorie (přihlášky se zachovají).`;
        },
    },
} as const;

export type Labels = typeof labels;
export type LabelCategory = keyof Labels;

export function t<C extends LabelCategory>(category: C, key: keyof Labels[C]): string {
    return labels[category][key] as string;
}

export function getFieldLabel(fieldName: string, formOverrides?: Record<string, string>): string {
    if (formOverrides && fieldName in formOverrides) {
        return formOverrides[fieldName];
    }
    const fieldLabels = labels.fields as Record<string, string>;
    return fieldLabels[fieldName] ?? fieldName;
}

// The registration templates send no prompts, and these properties have no generic label in `labels.fields`
const registrationFieldPrompts: Record<string, string> = {
    siCardNumber: labels.events.registrationModal.siChip,
    categoryId: labels.events.registrationModal.category,
};

const templateFieldPrompts: Record<string, Record<string, string>> = {
    createEvent: labels.eventForm.fields,
    updateEvent: labels.eventForm.fields,
    suspendMember: {reason: 'Důvod', note: 'Poznámka'},
    removeGroupMember: {reason: labels.fields.optionalReason},
    cancelInvitation: {reason: labels.fields.optionalReason},
    rejectInvitation: {reason: 'Důvod odmítnutí (volitelné)'},
    excuseRegistration: {reason: 'Důvod omluvy'},
    unregisterFromEvent: {reason: 'Důvod odhlášení'},
    registerForEvent: registrationFieldPrompts,
    editRegistration: registrationFieldPrompts,
};

export function withTemplateFieldPrompts<T extends {properties: Array<{name: string; prompt?: string}>}>(
    template: T,
    templateName: string,
): T {
    const prompts = templateFieldPrompts[templateName];
    if (!prompts) return template;
    return {
        ...template,
        properties: template.properties.map(p => (!p.prompt && prompts[p.name] ? {...p, prompt: prompts[p.name]} : p)),
    };
}

export function getConfirmLabel(templateName: string): string | undefined {
    return labels.confirmLabels[templateName];
}

export function getTemplateLabel(templateName: string): string | undefined {
    const templateLabels = labels.templates as Record<string, string>;
    return templateLabels[templateName];
}

export function getDialogTitleLabel(templateName: string): string | undefined {
    const dialogTitleLabels = labels.dialogTitles as Record<string, string>;
    return dialogTitleLabels[templateName];
}

export function templateLabel(templateName: string, template: { title?: string }): string {
    return getTemplateLabel(templateName) ?? template.title ?? templateName;
}

export function templateDialogTitle(templateName: string, template: { title?: string }): string {
    return getDialogTitleLabel(templateName) ?? templateLabel(templateName, template);
}

export function savedMessage(template: { title?: string }): string {
    return template.title ? `${template.title} — úspěšně uloženo` : labels.ui.savedSuccessfully;
}

export function getLinkLabel(rel: string): string | undefined {
    const linkLabels = labels.links as Record<string, string>;
    return linkLabels[rel];
}

export function getPermissionInfo(authority: string): { label: string; description: string } | undefined {
    return (labels.permissions as Record<string, { label: string; description: string } | undefined>)[authority];
}

export function getEnumLabel(enumType: string, value: string): string {
    const enumGroups = labels.enums as Record<string, Record<string, string>>;
    return enumGroups[enumType]?.[value] ?? value;
}

/** Label of each template property by its name, as the form shows it. */
export function fieldPromptsOf(
    template: {properties: Array<{name: string; prompt?: string}>},
    templateName: string,
): Record<string, string> {
    return Object.fromEntries(
        withTemplateFieldPrompts(template, templateName).properties.map(p => [p.name, p.prompt || getFieldLabel(p.name)]),
    );
}
