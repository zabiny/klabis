import {shouldFetchTargetData} from './halFormsUtils';

describe('shouldFetchTargetData', () => {
    it.each([
        [undefined, '/members/123', false],
        ['', '/members/123', false],
        ['/members/123', '/members/123', false],
        ['/api/members/123', '/members/123', false],
        ['/members/123', '/api/members/123', false],
        ['/members/456', '/members/123', true],
        ['/api/events/789', '/members/123', true],
        ['https://example.com/api/members/123', '/members/123', false],
        ['https://example.com/api/events/789', '/members/123', true],
        ['/members/123?view=edit', '/members/123', true],
        ['/members/123?view=edit', '/members/123?view=edit', false],
    ])('target %j on %s -> %s', (target, currentPathname, expected) => {
        expect(shouldFetchTargetData(target, currentPathname)).toBe(expected);
    });
});
