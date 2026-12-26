import {
    type CustomFieldFactory,
    expandHalFormsFieldFactory,
    type HalFormFieldFactory,
    type HalFormsInputProps
} from "./HalNavigator2/halforms";
import {isMultipleProperty} from "./HalNavigator2/halforms/utils";
import {type ReactElement, useEffect} from "react";
import {getIn, useFormikContext} from "formik";
import {HalFormsCheckboxGroup, HalFormsCountry, HalFormsInput, HalFormsMemberId, HalFormsMembershipFeeGroupChoice, HalFormsMoney, HalFormsSelect} from "./HalNavigator2/halforms/fields";
import {DetailRow} from "./UI";
import {FormGroupWrapper} from "./FormGroupWrapper";
import {getFieldLabel, labels} from "../localization";
import {LegalGuardianInputField} from "./legal-guardians/LegalGuardianInputField";
import {useEventTypes} from "../hooks/useEventTypes";
import {useMembershipFeeTypeOptions} from "../hooks/useMembershipFeeTypeOptions";

interface SubField {
    key: string;
    attr: string;
    prompt: string;
    type?: string;
}

// eslint-disable-next-line react-refresh/only-export-components
const SubFieldInput = ({props, sf}: {props: HalFormsInputProps; sf: SubField}): ReactElement => {
    const subProps = props.subElementProps(sf.attr, {prompt: sf.prompt, type: sf.type});
    return klabisCustomFieldFactory(sf.type ?? "", subProps) ?? <HalFormsInput {...subProps}/>;
};

const renderCompositeField = (props: HalFormsInputProps, subFields: SubField[]): ReactElement => {
    if (props.renderMode === 'input') {
        return <>
            {subFields.map(sf => (
                <DetailRow key={sf.key} label={sf.prompt}>
                    <SubFieldInput props={props} sf={sf}/>
                </DetailRow>
            ))}
        </>;
    }
    const baseName = props.prop.name.replace(/\.\d+$/, '');
    return <FormGroupWrapper label={props.prop.prompt || getFieldLabel(baseName)}>
        {subFields.map(sf => (
            <SubFieldInput key={sf.key} props={props} sf={sf}/>
        ))}
    </FormGroupWrapper>;
};

const ADDRESS_FIELDS: SubField[] = [
    {key: "street", attr: "street", prompt: labels.memberDetail.street},
    {key: "city", attr: "city", prompt: labels.memberDetail.city},
    {key: "postal", attr: "postalCode", prompt: labels.memberDetail.postalCode},
    {key: "country", attr: "country", prompt: labels.memberDetail.country, type: "Country"},
];

const IDENTITY_CARD_FIELDS: SubField[] = [
    {key: "cardNumber", attr: "cardNumber", prompt: labels.tables.identityCardNumber},
    {key: "validityDate", attr: "validityDate", prompt: labels.tables.identityCardValidityDate, type: "date"},
];

const AGE_RANGE_FIELDS: SubField[] = [
    {key: "minAge", attr: "minAge", prompt: labels.fields.minAge, type: "number"},
    {key: "maxAge", attr: "maxAge", prompt: labels.fields.maxAge, type: "number"},
];

const MEDICAL_COURSE_FIELDS: SubField[] = [
    {key: "completionDate", attr: "completionDate", prompt: labels.memberDetail.courseCompletionDate, type: "date"},
    {key: "validityDate", attr: "validityDate", prompt: labels.memberDetail.validity, type: "date"},
];

const TRAINER_LEVEL_OPTIONS = [
    {value: "T1", prompt: "T1"},
    {value: "T2", prompt: "T2"},
    {value: "T3", prompt: "T3"},
];

const REFEREE_LEVEL_OPTIONS = [
    {value: "R1", prompt: "R1"},
    {value: "R2", prompt: "R2"},
    {value: "R3", prompt: "R3"},
];

const renderLicenseField = (conf: HalFormsInputProps, levelOptions: {value: string; prompt: string}[], title: string): ReactElement => {
    const levelSubProps = conf.subElementProps("level", {prompt: labels.memberDetail.licenseLevel});
    const levelPropWithOptions = {...levelSubProps.prop, options: {inline: levelOptions}};
    const validitySubProps = conf.subElementProps("validityDate", {prompt: labels.memberDetail.validity, type: "date"});

    if (conf.renderMode === 'input') {
        return <>
            <DetailRow key="level" label={labels.memberDetail.licenseLevel}>
                <HalFormsSelect {...levelSubProps} prop={levelPropWithOptions}/>
            </DetailRow>
            <DetailRow key="validityDate" label={labels.memberDetail.validity}>
                <HalFormsInput {...validitySubProps}/>
            </DetailRow>
        </>;
    }
    return <FormGroupWrapper label={title}>
        <HalFormsSelect key="level" {...levelSubProps} prop={levelPropWithOptions}/>
        <HalFormsInput key="validityDate" {...validitySubProps}/>
    </FormGroupWrapper>;
};

const RULE_TYPE_OPTIONS = [
    {value: "PERCENTAGE", prompt: labels.membershipFees.percentageRuleOption},
    {value: "FIXED_AMOUNT", prompt: labels.fields.fixedAmount},
];

const FEE_AMOUNT_RULES = {czkOnly: true, positive: true, czkOnlyMessage: labels.memberFee.feesInCzkOnly};

/** A percentage rule has no fixed amount, so whatever was typed there is dropped instead of being validated and sent. */
// eslint-disable-next-line react-refresh/only-export-components
const FixedAmountField = ({detailLabel, ...conf}: HalFormsInputProps & {detailLabel?: string}): ReactElement | null => {
    const {values, setFieldValue} = useFormikContext();
    const name = conf.prop.name;
    const isPercentage = getIn(values, name.replace(/fixedAmount$/, "ruleType")) === "PERCENTAGE";
    const hasValue = getIn(values, name) !== null;

    useEffect(() => {
        if (isPercentage && hasValue) void setFieldValue(name, null);
    }, [isPercentage, hasValue, name, setFieldValue]);

    if (isPercentage) return null;
    const field = <HalFormsMoney {...conf} {...FEE_AMOUNT_RULES}/>;
    return detailLabel ? <DetailRow label={detailLabel}>{field}</DetailRow> : field;
};

// eslint-disable-next-line react-refresh/only-export-components
const PaymentRuleFormFields = (conf: HalFormsInputProps): ReactElement => {
    const {eventTypes} = useEventTypes();
    const eventTypeOptions = eventTypes.map(et => ({value: et.id, prompt: et.name}));

    const eventTypeSubProps = conf.subElementProps("eventTypeId", {prompt: labels.eventForm.fields.eventTypeId});
    const eventTypePropWithOptions = {...eventTypeSubProps.prop, options: {inline: eventTypeOptions}};

    const ruleTypeSubProps = conf.subElementProps("ruleType", {prompt: labels.fields.ruleType, type: "CoParticipationRuleType"});
    const ruleTypePropWithOptions = {...ruleTypeSubProps.prop, options: {inline: RULE_TYPE_OPTIONS}};

    const rankingSubProps = conf.subElementProps("rankingShortName", {prompt: labels.membershipFees.rankingCode});
    const percentSubProps = conf.subElementProps("percent", {prompt: labels.fields.percent, type: "number"});
    const fixedAmountSubProps = conf.subElementProps("fixedAmount", {prompt: labels.fields.fixedAmount, type: "Money"});

    if (conf.renderMode === 'input') {
        return <>
            <DetailRow label={labels.eventForm.fields.eventTypeId}>
                <HalFormsSelect {...eventTypeSubProps} prop={eventTypePropWithOptions}/>
            </DetailRow>
            <DetailRow label={labels.membershipFees.rankingCode}>
                <HalFormsInput {...rankingSubProps}/>
            </DetailRow>
            <DetailRow label={labels.fields.ruleType}>
                <HalFormsSelect {...ruleTypeSubProps} prop={ruleTypePropWithOptions}/>
            </DetailRow>
            <DetailRow label={labels.fields.percent}>
                <HalFormsInput {...percentSubProps}/>
            </DetailRow>
            <FixedAmountField {...fixedAmountSubProps} detailLabel={labels.fields.fixedAmount}/>
        </>;
    }

    const baseName = conf.prop.name.replace(/\.\d+$/, '');
    return <FormGroupWrapper label={conf.prop.prompt || getFieldLabel(baseName)}>
        <HalFormsSelect {...eventTypeSubProps} prop={eventTypePropWithOptions}/>
        <HalFormsInput {...rankingSubProps}/>
        <HalFormsSelect {...ruleTypeSubProps} prop={ruleTypePropWithOptions}/>
        <HalFormsInput {...percentSubProps}/>
        <FixedAmountField {...fixedAmountSubProps}/>
    </FormGroupWrapper>;
};

// eslint-disable-next-line react-refresh/only-export-components
const MembershipFeeTypeMultiSelectField = (conf: HalFormsInputProps): ReactElement => {
    const typeOptions = useMembershipFeeTypeOptions();
    const propWithTypeOptions = {...conf.prop, options: {inline: typeOptions}};
    return <HalFormsCheckboxGroup {...conf} prop={propWithTypeOptions}/>;
};

const changeTypeOfProperty = (prop: HalFormsInputProps, newType: string): HalFormsInputProps => {
    return {
        ...prop,
        prop: {...prop.prop, type: newType}
    } as HalFormsInputProps;
}

/**
 * Field types whose value identifies a person and therefore renders as the member picker.
 * "MemberId" is a club member; "UserId" is any user of the system (a family group parent need not
 * have a member profile) — both get their options from listMemberOptions today, since user and
 * member identities share one UUID.
 */
const MEMBER_PICKER_FIELD_TYPES = ['MemberId', 'UserId'];

const isMemberPickerFieldType = (fieldType: string): boolean => MEMBER_PICKER_FIELD_TYPES.includes(fieldType);

/**
 * Renders a single member/user picker field — read/write dropdown or, when readOnly, the resolved
 * member name. Used both for a standalone field and as the per-row renderer when the
 * property is multi: the base factory's `multi` branch detects that this widget exists for
 * the field type and routes the array through HalFormsCollectionField (D7), which recurses back
 * here per row with multiple:false — so this never needs to special-case collections itself.
 *
 * Only the explicit "MemberId"/"UserId" field type hint triggers the picker (D7) — a plain "UUID"
 * field is NOT assumed to be a person reference (it renders by its options/basic type
 * instead), since that assumption is exactly what caused multi UUID fields with link options
 * (coordinators, disciplineIds) to silently render as a single select.
 */
const memberIdFieldRenderer = (conf: HalFormsInputProps, extraProps?: {excludeIds?: string[]}): ReactElement => {
    // If backend already provides inline options, respect them instead of the member picker
    if (conf.prop.options?.inline) {
        return <HalFormsSelect {...conf} />;
    }
    // Backend always provides options.link for member-picker fields; trust it as-is.
    return <HalFormsMemberId {...conf} {...extraProps}/>;
};

export const klabisCustomFieldFactory: CustomFieldFactory = (fieldType: string, conf: HalFormsInputProps): ReactElement | null => {
    switch (fieldType) {
        case "Country":
            return <HalFormsCountry {...conf}/>;
        case "Money":
            // Membership fee amounts; every other money field keeps the generic rules.
            if (conf.prop.name === "yearlyFee") return <HalFormsMoney {...conf} {...FEE_AMOUNT_RULES}/>;
            if (conf.prop.name.endsWith("fixedAmount")) return <FixedAmountField {...conf}/>;
            return null;
        case "range": return <HalFormsInput {...changeTypeOfProperty(conf, 'text')}/>;
        case "MemberId":
        case "UserId": {
            return memberIdFieldRenderer(conf);
        }
        case "MembershipFeeGroupChoice":
            return <HalFormsMembershipFeeGroupChoice {...conf}/>;
        case "MembershipFeeTypeMultiSelect":
            return <MembershipFeeTypeMultiSelectField {...conf}/>;
        case "LegalGuardianInputRequest":
            if (isMultipleProperty(conf.prop)) return null;
            return <LegalGuardianInputField {...conf}/>;
        case "PaymentRuleRequest":
            // For multi/collection: return null so HalFormsCollectionField handles iteration.
            // For a single item (inside the collection): render sub-fields with custom select renderers.
            if (isMultipleProperty(conf.prop)) return null;
            return <PaymentRuleFormFields {...conf}/>;
        case "AddressRequest":
            return renderCompositeField(conf, ADDRESS_FIELDS);
        case "AgeRangeRequest":
            return renderCompositeField(conf, AGE_RANGE_FIELDS);
        case "IdentityCardDto":
            return renderCompositeField(conf, IDENTITY_CARD_FIELDS);
        case "MedicalCourseDto":
            return renderCompositeField(conf, MEDICAL_COURSE_FIELDS);
        case "TrainerLicenseDto":
            return renderLicenseField(conf, TRAINER_LEVEL_OPTIONS, conf.prop.prompt || labels.memberDetail.trainerLicense);
        case "RefereeLicenseDto":
            return renderLicenseField(conf, REFEREE_LEVEL_OPTIONS, conf.prop.prompt || labels.memberDetail.refereeLicense);
        default:
            return null;
    }
};

export const klabisFieldsFactory = expandHalFormsFieldFactory(klabisCustomFieldFactory);

/**
 * Creates a variant of klabisFieldsFactory that applies member-ID filtering.
 * Use when the caller already holds the group's current member/owner list and wants
 * to prevent the user from picking someone already in the group. Both picker field types
 * are filtered — a parent is identified by user id, a child by member id, and the two
 * share one UUID, so the same already-in-group list covers both.
 *
 * @param excludeIds - IDs to hide from the picker (already-in-group members)
 */
export const createMemberFilteredFactory = (
    excludeIds?: string[]
): HalFormFieldFactory => {
    if (!excludeIds || excludeIds.length === 0) return klabisFieldsFactory;

    return expandHalFormsFieldFactory((fieldType: string, conf: HalFormsInputProps): ReactElement | null => {
        if (isMemberPickerFieldType(fieldType)) {
            return memberIdFieldRenderer(conf, {excludeIds});
        }
        return null;
    });
};
