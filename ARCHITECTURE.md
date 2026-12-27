# Architecture

Ravioli Views has a one-way dependency chain:

```text
api <- core <- paper
```

Platform modules depend on Core; Core depends on API. API and Core must never import a server
platform. The `verifyModuleBoundaries` Gradle task enforces these restrictions for API and Core.

## Module ownership

### API

API contains only contracts that view and component authors program against:

- view/component base contracts;
- render, init, close, and click context contracts;
- renderables, click handlers, scheduling contracts, state, and refs.

It does not own reconciliation, mounted-session storage, effects, renderer implementations, or
platform lifecycle code.

### Core

Core is the shared implementation used by every platform adapter:

- `ViewRuntime` owns rendering, batching, managed scheduling, and cleanup;
- `ViewReconciler`, `RenderContextState`, effects, and patches implement reconciliation;
- `core.spi` defines the renderer, session, and render-context factory seams;
- `BaseViewSession` supplies shared mounted-session state;
- generic layout/pagination builders and virtual-container data sources live here.

Core code must use generic viewer, click-context, and renderable types. It must not import Bukkit,
Paper, or any future platform SDK.

### Paper

Paper owns only Bukkit-specific behavior:

- inventory creation and patch application;
- Bukkit event routing and view lifecycle integration;
- Paper render/init/close/click contexts and scheduler adapter;
- ItemStack renderables, editable-inventory behavior, and version compatibility adapters;
- thin layout and pagination type-specialization facades.

`ViewManager` opens and registers views. `PaperInventoryEvents` translates Bukkit events into an
active `ViewRuntime`; it does not own reconciliation or hook state.

## 2.0 package migrations

| Previous package | 2.0 package |
|------------------|-------------|
| `api.reconciliation.Patch` | `core.render.Patch` |
| `api.render.Renderer` | `core.spi.Renderer` |
| `api.session.IViewSession` | `core.spi.ViewSession` |
| `api.state.effect.Effect` | Core runtime internal |
| `paper.component.container.virtual.data.*DataSource` | `core.component.virtual.data.*DataSource` |

Paper layout and pagination component/builder names remain available. Their shared builder logic is
implemented in Core, while the Paper facades select Paper's viewer and context types.

## Adding another platform later

A future platform module should implement the Core SPI, construct one `ViewRuntime` per open view,
and supply platform contexts/renderables/event adapters. It should not copy reconciliation, hook,
scheduler-tracking, pagination-builder, layout-builder, or neutral data-source logic from Paper.
