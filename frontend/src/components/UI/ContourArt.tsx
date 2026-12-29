import type {ReactElement} from 'react';
import {CONTOURS} from './contours';

/** Decorative orienteering contour lines filling the closest positioned parent. */
export const ContourArt = (): ReactElement => (
    <svg className="pointer-events-none absolute inset-0 h-full w-full fill-none stroke-brand" viewBox="0 0 720 840"
         preserveAspectRatio="xMidYMid slice" aria-hidden="true">
        {CONTOURS.map(({d, index}, i) => (
            <path key={i} d={d} strokeWidth={index ? 2.25 : 1.25} strokeOpacity={index ? 0.5 : 0.32}/>
        ))}
    </svg>
);
