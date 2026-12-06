# Neo-Brutalist Design System

Handoff reference for the ten redesigned screens: `LoginView`, `UserView`,
`CustomerView`, `RoomView`, `ReservationView`, `PaymentView`,
`ExtraServiceView`, `CheckInOutView`, `DashboardView`, and the shared
`MainView` sidebar/header.

> All ten feature screens now use the Neo-Brutalist design. The final batch
> (`PaymentView`, `ExtraServiceView`, `CheckInOutView`, `DashboardView`) was
> implemented in one pass at the owner's request; build, automated tests, and
> manual GUI verification for that batch are intentionally deferred to a single
> final testing phase.

---

## 1. Palette

| Token | Hex | Usage |
|---|---|---|
| Ink Black | `#171717` | Borders, text, sidebar, table headers |
| Warm Cream | `#F3EFE5` | Page surfaces, header, login form panel |
| Acid Lime | `#D9FF43` | Primary actions, active navigation, selection |
| Signal Orange | `#FF633E` | Hover accents, destructive actions, focus rings |
| White | `#FFFFFF` | Cards, inputs, table rows |

JavaFX 17 CSS has no custom properties, so hex values are repeated in
`style.css` and must be copied from this table for new components.

## 2. Typography

- Display / headings: `"Arial Black"`, then system fallback.
- Body / labels / tables: `"Segoe UI"`, bold where emphasis is needed.
- No bundled font files are used or permitted for this pilot.

## 3. Visual rules

- Square corners: `-fx-background-radius: 0; -fx-border-radius: 0`.
- Thick borders: 2–3 px Ink Black.
- Hard offset shadow: `dropshadow(gaussian, #171717, 0, 0, N, N)`.
- Pressed state: translate by the shadow offset and remove the shadow.
- High contrast only; no grey-on-grey text.
- Active navigation: Acid Lime fill, Ink text, Orange hard shadow.

## 4. Isolation model

- All pilot styles use the `nb-` prefix, except the opt-in `.neo-dialog`
  class.
- Existing global selectors are untouched; the pilot section is appended to
  `src/main/resources/css/style.css`.
- `MainView` adds `nb-content-active` to the content container only while a
  redesigned screen is displayed (`UserView`, `CustomerView`, `RoomView`,
  `ReservationView`, `PaymentView`, `ExtraServiceView`, `CheckInOutView`,
  `DashboardView`). Other views keep the original content background and
  padding.
- Other views reuse base classes such as `primary-button`, `toolbar-bar`, and
  `table-card`; those base rules were not modified.

## 5. Class reference

### Shared shell (`MainView`)

| Class | Purpose |
|---|---|
| `nb-sidebar` | Ink sidebar with right border |
| `nb-brand`, `nb-brand-sub` | Lime brand and cream subtitle |
| `nb-divider` | Lime divider bar |
| `nb-nav-button` | Sidebar navigation item |
| `nb-nav-active` | Active navigation item |
| `nb-header` | Cream top header with bottom border |
| `nb-section-title` | Header section title |
| `nb-user-pill`, `nb-user-name`, `nb-user-role` | Signed-in user block |
| `nb-logout` | Logout button |
| `nb-content-active` | Cream surface, UserView only |

### Login (`LoginView`)

| Class | Purpose |
|---|---|
| `nb-login-root` | Cream full-screen background |
| `nb-login-card` | Split card with thick border and hard shadow |
| `nb-login-brand`, `nb-login-badge`, `nb-login-title`, `nb-login-sub`, `nb-login-note` | Ink brand panel |
| `nb-login-form`, `nb-login-heading` | Cream form panel |
| `nb-label`, `nb-field` | Form labels and inputs |
| `nb-primary` | Lime primary button |

### User management (`UserView`)

| Class | Purpose |
|---|---|
| `nb-user-view` | Root marker |
| `nb-card` | Unauthorized-state card |
| `nb-view-title`, `nb-view-subtitle`, `nb-count-badge` | Page header |
| `nb-toolbar` | Search and action bar |
| `nb-btn`, `nb-btn-primary`, `nb-btn-danger` | Toolbar buttons |
| `nb-table-card`, `nb-table` | Table frame and TableView |
| `nb-badge-admin`, `nb-badge-receptionist` | Role pills |

### Customer management (`CustomerView`)

| Class | Purpose |
|---|---|
| `nb-screen` | Root marker for the redesigned content surface |
| `nb-view-title`, `nb-view-subtitle`, `nb-count-badge` | Page header |
| `nb-toolbar` | Wrapping search and action bar |
| `nb-field`, `nb-btn`, `nb-btn-primary`, `nb-btn-danger` | Inputs and buttons |
| `nb-table-card`, `nb-table` | Table frame and TableView |
| `nb-card` | Unauthorized-state card |

### Room management (`RoomView`)

| Class | Purpose |
|---|---|
| `nb-screen` | Root marker for the redesigned content surface |
| `nb-view-title`, `nb-view-subtitle`, `nb-count-badge` | Page header |
| `nb-stat-total`, `nb-stat-available`, `nb-stat-occupied`, `nb-stat-maintenance` | Inventory statistics and status pills |
| `nb-toolbar` | Wrapping filter and availability bars |
| `nb-field`, `nb-combo`, `nb-date`, `nb-btn` | Inputs and buttons |
| `nb-table-card`, `nb-table` | Table frame and TableView |

### Reservation management (`ReservationView`)

| Class | Purpose |
|---|---|
| `nb-screen` | Root marker for the redesigned content surface |
| `nb-view-title`, `nb-view-subtitle`, `nb-count-badge` | Page header |
| `nb-title-compact` | Smaller title below 780 px content width |
| `nb-stat-total`, `nb-stat-confirmed`, `nb-stat-checked-in`, `nb-stat-cancelled` | Status statistics and pills |
| `nb-toolbar`, `nb-field`, `nb-combo`, `nb-date`, `nb-btn` | Filters, date pickers, and buttons |
| `nb-table-card`, `nb-table`, `nb-table-compact` | Table frame and dense data grid |
| `nb-table-action`, `nb-table-action-danger` | Compact row actions |

### Payment management (`PaymentView`)

| Class | Purpose |
|---|---|
| `nb-screen` | Root marker for the redesigned content surface |
| `nb-view-title`, `nb-view-subtitle` | Page header |
| `nb-info-line` | Orange-edged reservation context strip |
| `nb-toolbar`, `nb-field`, `nb-combo`, `nb-btn` | Reservation selector and history actions |
| `nb-fin-card`, `nb-fin-card-cream`, `nb-fin-card-dark`, `nb-fin-card-lime`, `nb-fin-card-orange` | Room charge, services, total bill, paid, and balance cards |
| `nb-fin-label`, `nb-fin-value` | Financial card typography |
| `nb-pay-status`, `nb-pay-paid`, `nb-pay-unpaid` | PAID / UNPAID indicator |
| `nb-method-cash`, `nb-method-card` | CASH / CARD history pills |
| `nb-table-card`, `nb-table` | Payment history frame and table |

### Extra services (`ExtraServiceView`)

| Class | Purpose |
|---|---|
| `nb-screen` | Root marker for the redesigned content surface |
| `nb-view-title`, `nb-view-subtitle`, `nb-count-badge` | Page header and order count |
| `nb-info-line` | Orange-edged reservation context strip |
| `nb-badge-food`, `nb-badge-laundry`, `nb-badge-money` | FOOD, LAUNDRY, and service-total pills |
| `nb-service-total` | Prominent selected-reservation service total |
| `nb-toolbar`, `nb-field`, `nb-combo`, `nb-btn`, `nb-btn-primary`, `nb-btn-danger` | Filters and order actions |
| `nb-table-card`, `nb-table` | Orders frame and table |
| `nb-charge-preview` | Live charge preview in the Add Service dialog |

### Check-in / check-out (`CheckInOutView`)

| Class | Purpose |
|---|---|
| `nb-screen` | Root marker for the redesigned content surface |
| `nb-view-title`, `nb-view-subtitle`, `nb-title-compact` | Responsive page header |
| `nb-stat-total`, `nb-stat-confirmed`, `nb-stat-checked-in`, `nb-stat-checked-out` | Stay statistics |
| `nb-toolbar`, `nb-field`, `nb-combo`, `nb-btn` | Search, status filter, and refresh |
| `nb-table-card`, `nb-table` | Reservation frame and table |
| `nb-table-action`, `nb-table-action-primary` | Check-in / check-out row actions |
| `nb-details-card`, `nb-detail-title` | Stay and final-bill panel |
| `nb-detail-key`, `nb-detail-value`, `nb-detail-item`, `nb-detail-total` | Responsive detail fields and bill total |

### Dashboard (`DashboardView`)

| Class | Purpose |
|---|---|
| `nb-dashboard`, `nb-dashboard-content` | Transparent scroll and content surfaces |
| `nb-view-title`, `nb-view-subtitle` | Page header |
| `nb-kpi-card`, `nb-kpi-card-plain`, `nb-kpi-card-lime`, `nb-kpi-card-orange`, `nb-kpi-card-dark` | Editorial KPI cards |
| `nb-kpi-label`, `nb-kpi-value` | KPI typography |
| `nb-occupancy-bar` | Lime occupancy progress bar |
| `nb-card-section-title` | Section headings inside cards |
| `nb-table-card`, `nb-table` | Today's check-ins frame and table |
| `nb-date`, `nb-btn`, `nb-count-badge` | Revenue date filters and period total |
| `nb-chart-container`, `nb-chart` | Revenue chart frame and Lime bar styling |
| `nb-empty-state` | Empty chart message |

### Dialogs (`AlertHelper`)

| Class / API | Purpose |
|---|---|
| `AlertHelper.applyNeoBrutalist(DialogPane)` | Adds `style.css` and `neo-dialog` to a dialog |
| `showInfoNeo`, `showWarningNeo`, `showErrorNeo`, `confirmNeo` | Themed alert variants |
| `.neo-dialog` | Scoped dialog styling |

The original `showInfo`, `showWarning`, `showError`, and `confirm` methods are
unchanged and still use the default JavaFX appearance.

## 6. Files changed by the redesign

- `src/main/resources/css/style.css` (appended `nb-*` sections only)
- `src/main/java/hotel/gui/LoginView.java`
- `src/main/java/hotel/gui/MainView.java`
- `src/main/java/hotel/gui/UserView.java`
- `src/main/java/hotel/gui/CustomerView.java`
- `src/main/java/hotel/gui/RoomView.java`
- `src/main/java/hotel/gui/ReservationView.java`
- `src/main/java/hotel/gui/PaymentView.java`
- `src/main/java/hotel/gui/ExtraServiceView.java`
- `src/main/java/hotel/gui/CheckInOutView.java`
- `src/main/java/hotel/gui/DashboardView.java`
- `src/main/java/hotel/gui/AlertHelper.java` (opt-in methods only)
- `docs/neo-brutalist-design.md` (this document)

No service, repository, model, schema, `pom.xml`, or test file was modified.

## 7. Extending the design to another screen

1. Add an `nb-` class to the view's root and to each visual region.
2. Reuse the shared `nb-` classes where the component matches the pilot.
3. Add new `nb-` rules at the end of the pilot CSS section; never edit the
   original selectors.
4. Do not change shared base classes used by unredesigned screens.
5. If the page needs the cream surface, add a conditional class in
   `MainView.showView` similar to `nb-content-active`.
6. Theme dialogs with `AlertHelper.applyNeoBrutalist(...)` and the `*Neo`
   alert variants.
7. Run `.\mvnw.cmd clean test` and manually inspect 1120×720 and 900×600.

## 8. Verification

- Baseline before batch 3: `Tests run: 256, Failures: 0, Errors: 0, Skipped: 0`.
- Pilot and batch 2 manual checks: admin and receptionist login, sidebar/header,
  UserView search, create/edit/reset/delete dialogs, unauthorized UserView
  state, window sizes 1120×720 and 900×600.
- Batch 3 implementation is complete, but its build, automated test run, and
  manual GUI verification are intentionally postponed to one final testing
  phase requested by the owner. Do not treat batch 3 as verified until that
  pass is recorded here.
- Screenshots go in `docs/screenshots/` when the owner captures them.

## 9. Known constraints

- JavaFX CSS has no variables, `box-shadow`, or letter-spacing; shadows use
  `-fx-effect` and pressed states use translation.
- "Arial Black" is expected from the operating system. If it is unavailable,
  JavaFX falls back to the default system font.
- TableView scrollbars and ComboBox popups keep platform styling; only the
  table body, headers, and closed ComboBox are themed.
- JavaFX chart internals keep some platform behavior even when themed; the
  plot background, axes, title, and bar fill use the Neo-Brutalist palette.
- Dialog icons are standard JavaFX alert graphics.
