# EdgeFlow 30-Action Hold-Swipe Design

## Goal

EdgeFlow should support 30 customizable actions without conflicting with Android's normal back gesture. The screen is divided into six edge areas: left top, left middle, left bottom, right top, right middle, and right bottom. Each area owns five configurable actions.

## Gesture Model

The direct trigger for every area is `hold + swipe inward`.

- On the left edge, the user touches an area, holds long enough to arm EdgeFlow, then swipes right into the screen.
- On the right edge, the user touches an area, holds long enough to arm EdgeFlow, then swipes left into the screen.
- Plain swipes should not execute EdgeFlow actions. This avoids fighting Android's back gesture.
- Releasing before the hold is armed cancels the gesture.

Once the inward hold-swipe is recognized, EdgeFlow opens a five-item action menu for that specific area. The user selects one of the five actions from that menu. This preserves 30 total customizable actions while keeping the edge gesture itself simple and consistent.

## Zones And Menus

The default layout will always include six fixed zones:

- `left_top`: left edge, 0% to 33.33%
- `left_middle`: left edge, 33.33% to 66.66%
- `left_bottom`: left edge, 66.66% to 100%
- `right_top`: right edge, 0% to 33.33%
- `right_middle`: right edge, 33.33% to 66.66%
- `right_bottom`: right edge, 66.66% to 100%

Each zone maps to a menu id, and each menu contains five configurable actions. Existing action types remain available: Back, Home, Recents, Notifications, Quick Settings, Volume Up, Volume Down, Split Screen, Pie/Menu, and Launch App if supported by the current app UI.

## Data Model

The current `EdgeZone` model stores one action per zone. It should change so a zone stores the menu to open, not a single final action. There are two reasonable implementation paths:

- Reuse `GestureAction.OpenPieMenu(menuId)` as the zone action and store five `PieMenuItem` rows for every zone menu.
- Add an explicit zone-menu relationship field if that keeps the code clearer.

The lower-risk path is to reuse `OpenPieMenu(menuId)` because the database already has `pie_menu_items` and `GestureAction.OpenPieMenu`.

The database prepopulate callback should seed six zones and 30 menu items. Existing installs with old zones need a migration or startup repair path that adds missing default zone menus without deleting user-customized data.

## App UI

The Custom Zones screen should show six fixed area cards grouped by edge and vertical position. Opening one area should let the user edit its five actions. Vertical boundary editing should be removed or hidden for this preset because the requested model is fixed 3 areas per side.

The phone visualizer should display three equal segments per edge and show that each segment opens a 5-action menu.

## Service Behavior

`EdgeOverlayService.EdgeHandleView` should arm a gesture only after the hold timeout. After arming, it should wait for an inward swipe crossing the movement threshold. Only then should it open that zone's five-item menu.

Current behavior where a non-held swipe executes the zone action should be removed. Current behavior where hold alone opens a menu should also be changed so the inward swipe is required.

Gesture logging should record the edge, zone/menu context, and selected action after the user chooses from the menu.

## Error Handling

If a zone has no matching menu items, the service should show a safe default five-item menu rather than crashing or doing nothing. If the database is missing one of the six fixed zones, startup repair should recreate that missing zone without overwriting existing configured menus.

## Testing

Unit tests should cover:

- Six default zones are generated with correct edges and fractions.
- Each default zone maps to a unique menu id.
- Each default menu has exactly five items.
- Gesture recognition ignores plain inward swipes.
- Gesture recognition ignores hold without inward swipe.
- Gesture recognition opens the correct area menu after hold plus inward swipe.

Manual verification should include building the debug APK and testing the app UI in simulator/bypass mode. Device verification should confirm the gesture no longer conflicts with Android back.
