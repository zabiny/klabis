import type {LucideIcon} from 'lucide-react'
import {
    Banknote,
    Calendar,
    Dumbbell,
    Heart,
    Home,
    Layers,
    Trophy,
    RefreshCw,
    Settings,
    Tag,
    Users,
    UsersRound,
    Wrench,
} from 'lucide-react'

const navIcons: Record<string, LucideIcon> = {
    home: Home,
    calendar: Calendar,
    events: Trophy,
    members: Users,
    groups: UsersRound,
    'training-groups': Dumbbell,
    legalGuardianGroups: Heart,
    'event-settings': Settings,
    syncOverview: RefreshCw,
    tags: Tag,
    account: Banknote,
    settings: Settings,
    'application-management': Wrench,
}

export const getNavIcon = (rel: string): LucideIcon => navIcons[rel] ?? Layers
