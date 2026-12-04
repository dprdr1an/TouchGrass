import type { CriteriaType, Difficulty, QuestCategory } from '../types.js';

/**
 * Development seed content, adapted from the Android prototype's DataRepository.
 *
 * DEMO DATA: place names, distances and availability text are illustrative only. They don't
 * describe real locations, and distances aren't computed from the user's position.
 */
export interface SeedQuest {
  slug: string;
  title: string;
  category: QuestCategory;
  difficulty: Difficulty;
  xpReward: number;
  durationMinutes: number;
  distanceLabel: string;
  locationLabel: string;
  isAtHome?: boolean;
  isGroup?: boolean;
  availabilityLabel?: string;
  /** Hours from acceptance to deadline; omitted = end of the user's local day. */
  completionWindowHours?: number;
  description: string;
  steps: string[];
  tip: string;
  /**
   * Provider-neutral art key (one of QUEST_IMAGE_KEYS). The Android app maps it to a bundled
   * illustration; unknown keys fall back to a neutral default. Never a platform resource ID.
   */
  imageKey: QuestImageKey;
  featuredRank?: number;
}

/** Every quest illustration the apps bundle. Keep in sync with Android's util/Icons.questPhoto. */
export const QUEST_IMAGE_KEYS = [
  'golden_hour', 'park_loop', 'picnic', 'sketch_park', 'call_someone', 'tree_spotting', 'bird_watch',
  'bike_brunch', 'hilltop_hike', 'plant_something', 'no_phone_coffee', 'farmers_market', 'sunrise_stretch',
  'trail_run', 'frisbee', 'cloud_watch', 'stargazing',
] as const;
export type QuestImageKey = (typeof QUEST_IMAGE_KEYS)[number];

export const SEED_QUESTS: SeedQuest[] = [
  {
    slug: 'golden-hour-walk', title: 'Golden Hour Walk', category: 'Outdoors', difficulty: 'Easy',
    xpReward: 250, durationMinutes: 30, distanceLabel: '0.8 mi', locationLabel: 'Riverside Park (demo)',
    availabilityLabel: 'Best around sunset', featuredRank: 1,
    description: 'Trade blue light for golden light. Take an easy walk while the sky puts on its best show.',
    steps: ['Head to Riverside Park before sunset.', 'Walk the river loop for at least 30 minutes.', 'Check in when you finish your walk.'],
    tip: 'Bring water and invite a friend for bonus good vibes.',
    imageKey: 'golden_hour',
  },
  {
    slug: 'park-loop-challenge', title: 'Park Loop Challenge', category: 'Outdoors', difficulty: 'Medium',
    xpReward: 200, durationMinutes: 45, distanceLabel: '1.2 mi', locationLabel: 'Central Park Loop (demo)',
    availabilityLabel: 'Before sunset',
    description: 'Lace up and finish one full lap of the park loop. No scrolling, only scenery.',
    steps: ['Start at the main park gate.', 'Complete one full lap of the loop trail.', 'Check in at the finish before sunset.'],
    tip: 'Keep your phone in your pocket and count the dogs you pass instead.',
    imageKey: 'park_loop',
  },
  {
    slug: 'picnic-with-friends', title: 'Picnic With Friends', category: 'Social', difficulty: 'Easy',
    xpReward: 220, durationMinutes: 30, distanceLabel: '0.8 mi', locationLabel: 'Riverside Park (demo)',
    isGroup: true, availabilityLabel: 'Weekend afternoons', completionWindowHours: 72, featuredRank: 2,
    description: 'Pack some snacks, grab a blanket and catch up with your people, face to face.',
    steps: ['Invite at least one friend.', 'Set up your picnic somewhere green.', 'Check in together at the park.'],
    tip: 'Everyone brings one snack. Nobody brings their phone to the blanket.',
    imageKey: 'picnic',
  },
  {
    slug: 'sketch-in-the-park', title: 'Sketch in the Park', category: 'Creative', difficulty: 'Easy',
    xpReward: 180, durationMinutes: 45, distanceLabel: '0.5 mi', locationLabel: 'Maple Square Park (demo)',
    completionWindowHours: 48, featuredRank: 3,
    description: 'Grab a pencil and draw what you see. Skill level: irrelevant. Vibes: immaculate.',
    steps: ['Bring a notebook and something to draw with.', 'Pick one spot and sketch it for 30 minutes.', 'Check in when your masterpiece is done.'],
    tip: 'Try drawing the same tree twice: once fast, once slow.',
    imageKey: 'sketch_park',
  },
  {
    slug: 'call-someone-you-miss', title: 'Call Someone You Miss', category: 'Social', difficulty: 'Easy',
    xpReward: 150, durationMinutes: 30, distanceLabel: '0.8 mi', locationLabel: 'Your favorite bench',
    description: 'Step outside, find a nice spot, and call someone you haven’t talked to in a while.',
    steps: ['Walk to a bench or quiet spot outside.', 'Call (not text!) someone you miss.', 'Check in after you hang up.'],
    tip: 'Ask them about something you used to do together.',
    imageKey: 'call_someone',
  },
  {
    slug: 'tree-spotting', title: 'Tree Spotting', category: 'Outdoors', difficulty: 'Easy',
    xpReward: 160, durationMinutes: 40, distanceLabel: '0.6 mi', locationLabel: 'Botanical Garden (demo)',
    completionWindowHours: 72, featuredRank: 4,
    description: 'How many kinds of trees live near you? Go find out and meet at least five.',
    steps: ['Head to the Botanical Garden.', 'Find five different kinds of trees.', 'Check in at the garden’s main lawn.'],
    tip: 'Look at the leaves and the bark. They’re the easiest clues.',
    imageKey: 'tree_spotting',
  },
  {
    slug: 'bird-watching', title: 'Bird Watching', category: 'Outdoors', difficulty: 'Easy',
    xpReward: 170, durationMinutes: 30, distanceLabel: '0.9 mi', locationLabel: 'Lakeside Path (demo)',
    availabilityLabel: 'Early morning', completionWindowHours: 24,
    description: 'Slow down, look up and listen. Spot three different birds along the lake.',
    steps: ['Walk to the Lakeside Path in the morning.', 'Spot and note three different birds.', 'Check in at the lake viewpoint.'],
    tip: 'Birds are most active right after sunrise.',
    imageKey: 'bird_watch',
  },
  {
    slug: 'bike-to-brunch', title: 'Bike to Brunch', category: 'Outdoors', difficulty: 'Medium',
    xpReward: 260, durationMinutes: 60, distanceLabel: '2.4 mi', locationLabel: 'Harbor Bike Path (demo)',
    isGroup: true, availabilityLabel: 'Weekend mornings', completionWindowHours: 72,
    description: 'Earn your pancakes. Ride the harbor path to brunch with a friend.',
    steps: ['Meet your friend at the start of the bike path.', 'Ride the harbor path to your brunch spot.', 'Check in when you arrive.'],
    tip: 'Wear a helmet and pick a place with outdoor seating.',
    imageKey: 'bike_brunch',
  },
  {
    slug: 'hilltop-hike', title: 'Hilltop Hike', category: 'Outdoors', difficulty: 'Hard',
    xpReward: 400, durationMinutes: 150, distanceLabel: '4.1 mi', locationLabel: 'Eagle Hill Trail (demo)',
    completionWindowHours: 72,
    description: 'A proper climb with a proper view. Reach the top and soak it in.',
    steps: ['Start at the Eagle Hill trailhead.', 'Hike all the way to the summit marker.', 'Check in at the top and enjoy the view.'],
    tip: 'Pack a snack and at least one liter of water.',
    imageKey: 'hilltop_hike',
  },
  {
    slug: 'plant-something', title: 'Plant Something', category: 'Outdoors', difficulty: 'Easy',
    xpReward: 140, durationMinutes: 30, distanceLabel: '0 mi', locationLabel: 'At home',
    isAtHome: true, availabilityLabel: 'Any time this week', completionWindowHours: 168,
    description: 'Grow something of your own: a herb, a flower or a tiny succulent.',
    steps: ['Get a pot, soil and seeds or a small plant.', 'Plant it and give it some water.', 'Check in with your new leafy friend.'],
    tip: 'Basil and mint are almost impossible to mess up.',
    imageKey: 'plant_something',
  },
  {
    slug: 'no-phone-coffee', title: 'No-Phone Coffee', category: 'Food', difficulty: 'Easy',
    xpReward: 180, durationMinutes: 30, distanceLabel: '0.3 mi', locationLabel: 'Corner Café (demo)',
    description: 'Order a coffee and enjoy it with zero screens. Just you, your drink and the world.',
    steps: ['Walk to a nearby café.', 'Leave your phone face-down in your bag.', 'Check in when your cup is empty.'],
    tip: 'People-watching counts as an activity.',
    imageKey: 'no_phone_coffee',
  },
  {
    slug: 'farmers-market-haul', title: 'Farmers Market Haul', category: 'Food', difficulty: 'Medium',
    xpReward: 200, durationMinutes: 60, distanceLabel: '1.5 mi', locationLabel: 'Saturday Market (demo)',
    isGroup: true, availabilityLabel: 'Saturday mornings', completionWindowHours: 168,
    description: 'Meet the people who grow your food and bring home something fresh.',
    steps: ['Visit the Saturday Market.', 'Buy one fruit or vegetable you’ve never tried.', 'Check in at the market entrance.'],
    tip: 'Go early: the best stuff sells out fast.',
    imageKey: 'farmers_market',
  },
  {
    slug: 'sunrise-stretch', title: 'Sunrise Stretch', category: 'Fitness', difficulty: 'Easy',
    xpReward: 150, durationMinutes: 20, distanceLabel: '0.2 mi', locationLabel: 'Your nearest park',
    availabilityLabel: 'Around sunrise', completionWindowHours: 24,
    description: 'Wake up with the sun and stretch it out in the fresh morning air.',
    steps: ['Head outside early in the morning.', 'Do a 15-minute stretch routine.', 'Check in as the sun comes up.'],
    tip: 'Bring a towel or mat if the grass is wet.',
    imageKey: 'sunrise_stretch',
  },
  {
    slug: 'trail-run-5k', title: 'Trail Run 5K', category: 'Fitness', difficulty: 'Hard',
    xpReward: 350, durationMinutes: 45, distanceLabel: '3.1 mi', locationLabel: 'Ridge Trail (demo)',
    completionWindowHours: 48,
    description: 'Swap the treadmill for dirt, roots and fresh air. Run (or jog) a full 5K.',
    steps: ['Warm up at the Ridge Trail entrance.', 'Run the 5K loop at your own pace.', 'Check in at the finish post.'],
    tip: 'Start slower than you think. Hills are sneaky.',
    imageKey: 'trail_run',
  },
  {
    slug: 'frisbee-in-the-park', title: 'Frisbee in the Park', category: 'Social', difficulty: 'Medium',
    xpReward: 210, durationMinutes: 60, distanceLabel: '0.7 mi', locationLabel: 'Riverside Park (demo)',
    isGroup: true, completionWindowHours: 72,
    description: 'Round up a crew and toss a frisbee until someone makes an epic catch.',
    steps: ['Invite two or more friends.', 'Play for at least 45 minutes.', 'Check in together before you leave.'],
    tip: 'No frisbee? A ball works too.',
    imageKey: 'frisbee',
  },
  {
    slug: 'cloud-watching', title: 'Cloud Watching', category: 'Relax', difficulty: 'Easy',
    xpReward: 120, durationMinutes: 20, distanceLabel: '0.4 mi', locationLabel: 'Open Field (demo)',
    description: 'Lie on the grass and find shapes in the clouds. Literally touch grass.',
    steps: ['Find an open, grassy spot.', 'Lie back and watch the sky for 15 minutes.', 'Check in and name your best cloud.'],
    tip: 'A dragon-shaped cloud is worth bragging about.',
    imageKey: 'cloud_watch',
  },
  {
    slug: 'stargazing-session', title: 'Stargazing Session', category: 'Relax', difficulty: 'Easy',
    xpReward: 200, durationMinutes: 45, distanceLabel: '1.0 mi', locationLabel: 'Lookout Point (demo)',
    isGroup: true, availabilityLabel: 'After dark', completionWindowHours: 24, featuredRank: 5,
    description: 'Leave the city lights behind for a bit and count the stars instead.',
    steps: ['Go to Lookout Point after dark.', 'Let your eyes adjust for 10 minutes.', 'Check in and spot at least one constellation.'],
    tip: 'Bring a blanket. It gets chilly at night.',
    imageKey: 'stargazing',
  },
];

export interface SeedAchievement {
  slug: string;
  name: string;
  description: string;
  iconKey: string;
  criteriaType: CriteriaType;
  threshold: number;
  criteriaParam?: string;
}

/** Order here is display order. Criteria are evaluated by src/domain/achievements.ts. */
export const SEED_ACHIEVEMENTS: SeedAchievement[] = [
  { slug: 'first-step', name: 'First Step', description: 'Complete your first quest', iconKey: 'leaf', criteriaType: 'quests_completed', threshold: 1 },
  { slug: 'on-fire', name: 'On Fire', description: 'Keep a 7-day streak', iconKey: 'flame', criteriaType: 'streak_days', threshold: 7 },
  { slug: 'trail-scout', name: 'Trail Scout', description: 'Finish 10 outdoor quests', iconKey: 'flag', criteriaType: 'category_completed', threshold: 10, criteriaParam: 'Outdoors' },
  { slug: 'social-butterfly', name: 'Social Butterfly', description: 'Do 5 quests with friends', iconKey: 'user', criteriaType: 'group_quests_completed', threshold: 5 },
  { slug: 'early-bird', name: 'Early Bird', description: 'Check in before 7 AM', iconKey: 'sun', criteriaType: 'early_check_in', threshold: 1 },
  { slug: 'explorer', name: 'Explorer', description: 'Complete 15 different quests', iconKey: 'pin', criteriaType: 'distinct_quests_completed', threshold: 15 },
  { slug: 'offline-legend', name: 'Offline Legend', description: 'Spend 100 hours on quests', iconKey: 'clock', criteriaType: 'hours_on_quests', threshold: 100 },
  { slug: 'star-gazer', name: 'Star Gazer', description: 'Check in after 8 PM three times', iconKey: 'sparkles', criteriaType: 'night_check_in', threshold: 3 },
  { slug: 'champion', name: 'Champion', description: 'Reach Level 10', iconKey: 'trophy', criteriaType: 'level_reached', threshold: 10 },
];

export interface SeedChallenge {
  slug: string;
  title: string;
  description: string;
  imageKey: string;
  metric: 'quests_completed' | 'xp_earned' | 'outdoor_minutes';
  metricParam?: string;
  target: number;
  /** Window relative to the moment the seed first creates the challenge. */
  startOffsetDays: number;
  durationDays: number;
}

/**
 * DEMO challenge definitions. Every goal uses data the app can actually check: completed
 * quests, earned XP, or self-reported outdoor-session minutes (clearly labelled). No
 * participants are seeded; member counts start at zero.
 */
export const SEED_CHALLENGES: SeedChallenge[] = [
  {
    slug: 'trail-explorer', title: 'Trail Explorer Challenge', imageKey: 'hike',
    description: 'Get out on the trails this week. Complete five outdoor quests before the challenge ends.',
    metric: 'quests_completed', metricParam: 'Outdoors', target: 5, startOffsetDays: -1, durationDays: 7,
  },
  {
    slug: 'weekend-outside', title: 'Weekend Outside', imageKey: 'hills',
    description: 'Log four hours outside with the outdoor-session timer. Time is self-reported: start it when you head out, stop it when you are back.',
    metric: 'outdoor_minutes', target: 240, startOffsetDays: 0, durationDays: 3,
  },
  {
    slug: 'xp-sprint', title: '30-Day XP Sprint', imageKey: 'hike',
    description: 'Earn 2,000 XP from quests in 30 days. Every completed quest counts.',
    metric: 'xp_earned', target: 2000, startOffsetDays: -2, durationDays: 30,
  },
  {
    slug: 'social-season', title: 'Social Season', imageKey: 'hills',
    description: 'Starts next week: complete four social quests with friends or family.',
    metric: 'quests_completed', metricParam: 'Social', target: 4, startOffsetDays: 7, durationDays: 14,
  },
];
