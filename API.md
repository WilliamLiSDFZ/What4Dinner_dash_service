# What4Dinner Dash Service — API

HTTP API reference for the What4Dinner backend.

## Base URL

| Environment | Base URL |
|-------------|----------|
| Local       | `http://localhost:8082/api` |

The server runs on port **8082** with a context path of **`/api`** (`server.port` / `server.servlet.context-path`). Every path below is relative to the base URL — e.g. `GET /v1/recipe` is `http://localhost:8082/api/v1/recipe`.

Endpoints are versioned under `/v1`.

## Authentication

The service is a stateless OAuth2 **resource server**. All endpoints require a valid RS256 JWT except where noted as _Public_.

Send the token as a Bearer header:

```
Authorization: Bearer <jwt>
```

Token expectations:

- Signed with the RSA private key; verified against the configured public key (`jwt.public-key`).
- `sub` — the user's UUID (used to scope user-owned resources).
- `email` — the user's email.
- `iss` — `what4dinner-auth`.
- Expiry per `jwt.expiration-minutes` (default 60).

Tokens are minted by the auth service; this service validates them. `JWTService` (`generateToken` / `generateShortTermToken` / `exchangeToken`) can also issue tokens when needed.

Responses:

- `401 Unauthorized` — missing, malformed, expired, or invalid-signature token.
- `403 Forbidden` — authenticated but not permitted.

## API index

Every endpoint below links to its full section. All require a Bearer token except `/v1/health`.

### Recipe

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/recipe`](#get-v1recipe--list-my-familys-recipes) | Every recipe in my family, with favorite / like state |
| `POST` | [`/v1/recipe`](#post-v1recipe--create-a-recipe) | Create a recipe with steps, ingredients and images |
| `POST` | [`/v1/recipe/generate`](#post-v1recipegenerate--generate-a-recipe-from-photos) | **AI**: generate a recipe from photos (async) |
| `POST` | [`/v1/recipe/generate/link`](#post-v1recipegeneratelink--generate-a-recipe-from-a-share-link) | **AI**: generate a recipe from a Xiaohongshu share link (async) |
| `GET` | [`/v1/recipe/generate/{taskId}`](#get-v1recipegeneratetaskid--poll-a-generation-task) | Poll an AI generation task |
| `GET` | [`/v1/recipe/{recipeId}`](#get-v1reciperecipeid--recipe-detail) | Full recipe: images, steps, ingredients |
| `POST` | [`/v1/recipe/{recipeId}/image`](#post-v1reciperecipeidimage--attach-photos-to-a-recipe) | Attach user photos to a recipe |
| `POST` | [`/v1/recipe/{recipeId}/image/generate`](#post-v1reciperecipeidimagegenerate--generate-a-dish-photo) | **AI**: generate a photo of the finished dish (async) |
| `DELETE` | [`/v1/recipe/{recipeId}`](#delete-v1reciperecipeid--delete-a-recipe) | Delete a recipe and everything under it |

### Favorite

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/favorite`](#get-v1favorite--list-my-favorites) | Recipes I have favorited |
| `PATCH` | [`/v1/favorite/{recipeId}`](#patch-v1favoriterecipeid--set-favorite-status) | Favorite / unfavorite a recipe |

### Like

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/like/{recipeId}`](#get-v1likerecipeid--read-like-status) | Like count + whether I liked it |
| `PATCH` | [`/v1/like/{recipeId}`](#patch-v1likerecipeid--like-or-unlike-a-recipe) | Like / unlike a recipe |

### Ingredient

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/ingredient`](#get-v1ingredient--list-my-familys-ingredients) | My family's ingredients |
| `POST` | [`/v1/ingredient`](#post-v1ingredient--add-an-ingredient) | Add an ingredient |
| `DELETE` | [`/v1/ingredient/{ingredientId}`](#delete-v1ingredientingredientid--remove-an-ingredient) | Remove an ingredient |

### Image

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | [`/v1/image/upload-url`](#post-v1imageupload-url--get-a-signed-upload-url) | Signed URL to upload an image to GCS |

### User

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/user/me`](#get-v1userme--my-profile) | My profile |

### Family

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/family`](#get-v1family--my-family) | My family, members, background image |
| `POST` | [`/v1/family/invite`](#post-v1familyinvite--create-an-invite-code) | One-time code to invite someone into my family |
| `POST` | [`/v1/family/join`](#post-v1familyjoin--join-a-family-with-a-code) | Redeem an invite code and move into that family |

### Setting

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/setting`](#get-v1setting--read-settings) | Read settings, grouped by scope |
| `PATCH` | [`/v1/setting`](#patch-v1setting--update-settings) | Update settings (partial) |

### Shopping list

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/shopping-list`](#get-v1shopping-list--read-the-shopping-list) | Selected recipes + de-duplicated ingredients with checked state |
| `PUT` | [`/v1/shopping-list/recipes/{recipeId}`](#put-v1shopping-listrecipesrecipeid--add-a-recipe) | Add a recipe to the list |
| `DELETE` | [`/v1/shopping-list/recipes/{recipeId}`](#delete-v1shopping-listrecipesrecipeid--remove-a-recipe) | Remove a recipe from the list |
| `PATCH` | [`/v1/shopping-list/ingredients/{ingredientId}`](#patch-v1shopping-listingredientsingredientid--check-or-uncheck-an-ingredient) | Mark an ingredient bought / not bought |

### Health

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | [`/v1/health`](#get-v1health--liveness-probe) | Liveness probe (public) |
## Endpoints

### `GET /v1/recipe` — list my family's recipes

_Authenticated._ Returns summaries of every recipe in the caller's **family** (resolved from the JWT `sub` claim → `users.family_id`), including ones uploaded by relatives.

**Request**

```
GET /api/v1/recipe
Authorization: Bearer <jwt>
```

**Response** `200 OK`

```json
[
  {
    "id": "b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f",
    "title": "西红柿炒鸡蛋",
    "description": "家常快手菜",
    "status": "done",
    "favorited": true,
    "liked": false,
    "likeCount": 12,
    "coverUrl": "https://storage.googleapis.com/…&X-Goog-Signature=…"
  }
]
```

| Field | Type | Notes |
|-------|------|-------|
| `id` | UUID | Recipe id |
| `title` | string | Recipe name |
| `description` | string \| null | Short description / notes |
| `status` | string | `pending` or `done` |
| `favorited` | boolean | Whether **you** have favorited it |
| `liked` | boolean | Whether **you** have liked it |
| `likeCount` | int | Total likes across **all** users |
| `coverUrl` | string \| null | **Signed GET URL** of the cover photo, not an object key. `null` when the recipe has no usable photo |

`favorited` and `liked` are **your own** state; `likeCount` is the global total. A row can therefore read `liked: false` with a non-zero `likeCount` — the same semantics as `GET /v1/like/{recipeId}`, which stays available for refreshing a single recipe.

**`coverUrl` saves a round trip per recipe** — the list can be rendered with pictures without fetching each recipe's detail. It is the image marked as the cover; if none is marked, it falls back to the recipe's first photo by `displayOrder`. A photo still being generated does not count, so a recipe mid-generation keeps `coverUrl: null` rather than showing a broken image.

Like every image URL in this API it is **short-lived** (`gcs.signed-url-minutes`, default 15) — re-fetch the list rather than caching the URLs. If storage is unconfigured the field is `null` for every recipe and the list still returns `200`.

Returns an empty array `[]` if the family has no recipes.

**Errors**

| Status | When |
|--------|------|
| `401 Unauthorized` | No / invalid token |

**Example**

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8082/api/v1/recipe
```

### `POST /v1/recipe` — create a recipe

_Authenticated._ Creates a recipe together with its ordered steps and each step's ingredients, **in a single transaction** — if any part is rejected, nothing is written.

The owning `user_id` comes from the JWT `sub` claim and `family_id` from that user's family; neither is accepted from the request.

**Request**

```
POST /api/v1/recipe
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "title": "西红柿炒鸡蛋",
  "description": "家常快手菜",
  "prepTimeMinutes": 5,
  "cookTimeMinutes": 10,
  "isPublic": false,
  "steps": [
    {
      "instruction": "鸡蛋打散炒熟",
      "isOptional": false,
      "imageKeys": ["family/596162e9-…/step/ab12….jpg"],
      "ingredients": [
        { "ingredientId": "0822ac43-…", "amount": 2, "unit": "个", "prepNote": "打散" }
      ]
    },
    {
      "instruction": "加西红柿翻炒",
      "ingredients": [
        { "ingredientId": "dedaabbb-…", "amountText": "两个", "isOptional": true }
      ]
    }
  ]
}
```

| Field | Type | Notes |
|-------|------|-------|
| `title` | string | **Required.** Trimmed before storing |
| `description` | string \| null | Optional |
| `prepTimeMinutes` / `cookTimeMinutes` | int \| null | Optional. Must not be negative |
| `isPublic` | boolean \| null | Optional, defaults `false` |
| `steps` | array \| null | Optional. May be omitted or `[]` for a header-only recipe |
| `steps[].instruction` | string \| null | |
| `steps[].isOptional` | boolean \| null | Defaults `false` |
| `steps[].imageKeys` | array \| null | Optional object keys from `POST /v1/image/upload-url`. Any number per step |
| `steps[].ingredients[].ingredientId` | UUID | **Required** in each entry. Must already exist **in the caller's family** |
| `steps[].ingredients[].amount` | number \| null | Must not be negative |
| `steps[].ingredients[].amountText` | string \| null | Free text, e.g. `"两个"` |
| `steps[].ingredients[].unit` | string \| null | |
| `steps[].ingredients[].isOptional` | boolean \| null | Defaults `false` |
| `steps[].ingredients[].prepNote` | string \| null | |

**Step ordering is positional.** `step_order` is assigned from each step's index in the array (1-based); clients never send it.

**Ingredients must pre-exist.** Create them first with `POST /v1/ingredient`; this endpoint never creates them implicitly. An id that does not exist — or belongs to another family — is a `400`.

**Step images are optional and validated.** Upload each image first via `POST /v1/image/upload-url` with `"purpose": "step"`, then pass the returned `objectName` values in `imageKeys`. A step may carry any number of images; omit the field or send `[]` for none. Ordering is insertion order — the table has no explicit ordering column.

Because `imageKeys` is the one place a client supplies a storage key rather than the server generating it, each key must start with `family/{your familyId}/` and must not contain `..`; anything else is a `400`. This prevents attaching another family's object to your recipe. Keys are checked for ownership and shape, **not** existence — a key whose object was never uploaded is accepted.

**`status` is always `done`.** `pending` is reserved for the AI generation pipeline.

**The flat ingredient list is derived, not sent.** The server writes one `recipe_ingredients` row per *distinct* ingredient used across all steps. That row is marked optional only when **every** occurrence of it was optional — an ingredient that is required in any step counts as required for the recipe.

**Response** `201 Created`

```json
{
  "id": "e952e2e4-4e02-4802-8de1-81bb4fbfa150",
  "title": "西红柿炒鸡蛋",
  "description": "家常快手菜",
  "status": "done",
  "favorited": false,
  "liked": false,
  "likeCount": 0
}
```

Same shape as the `GET /v1/recipe` items — a freshly created recipe is naturally unfavorited, unliked, at zero likes, and with `coverUrl: null`, since photos are attached in a separate call. The nested structure is not echoed back; use the returned `id` with [`GET /v1/recipe/{recipeId}`](#get-v1reciperecipeid--recipe-detail).

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Missing body, blank `title`, negative time or `amount`, missing `ingredientId`, an `ingredientId` not in the caller's family, or an `imageKey` that is blank, over 1024 chars, or not under `family/{your familyId}/` |
| `401 Unauthorized` | No / invalid token |

**Example**

```bash
curl -X POST \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"番茄炒蛋","steps":[{"instruction":"炒","ingredients":[{"ingredientId":"0822ac43-…","amount":2}]}]}' \
  http://localhost:8082/api/v1/recipe
```

---

### `POST /v1/recipe/generate` — generate a recipe from photos

_Authenticated._ Submits photos of a recipe for AI analysis. Returns **immediately** — the work runs in the background.

Upload each photo first via `POST /v1/image/upload-url` with `"purpose": "recipe-raw"`, then send the keys here. They are stored in `recipe_raw_images` (the AI input record, distinct from `recipe_images` display photos).

**Request**

```
POST /api/v1/recipe/generate
Authorization: Bearer <jwt>
Content-Type: application/json

{ "imageKeys": ["family/596162e9-…/recipe-raw/ab12….jpg"] }
```

| Field | Type | Notes |
|-------|------|-------|
| `imageKeys` | array | **Required**, non-empty, at most **10**. Keys under `family/{your familyId}/`, max 1024 chars |

**Response** `202 Accepted` — accepted, **not** finished:

```json
{
  "taskId": "3f2a…",
  "recipeId": "9c81…",
  "status": "pending",
  "errorMessage": null
}
```

The recipe row **already exists** at `status: "pending"` with a placeholder title, so `recipeId` is usable immediately. Poll the task for the outcome.

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Missing body, empty `imageKeys`, more than 10, or a key that is blank / over 1024 chars / not under `family/{your familyId}/` / containing `..` |
| `401 Unauthorized` | No / invalid token |
| `503 Service Unavailable` | The model or the task store is not configured/reachable — nothing is written |

---

### `POST /v1/recipe/generate/link` — generate a recipe from a share link

_Authenticated._ Takes a **Xiaohongshu** share link, fetches the post's text and photos server-side, and generates a recipe from them. Returns **immediately**; the fetch and the generation both happen in the background.

Unlike [`/generate`](#post-v1recipegenerate--generate-a-recipe-from-photos), the client uploads nothing — there is no `POST /v1/image/upload-url` step. The post's photos are downloaded by the backend, stored under `family/{familyId}/recipe-raw/`, and recorded in `recipe_raw_images` exactly as if they had been uploaded.

**Request**

```
POST /api/v1/recipe/generate/link
Authorization: Bearer <jwt>
Content-Type: application/json

{ "shareText": "26 【小炒黄牛肉！香辣下饭太绝了🥩🌶️ - 搞一碗好菜778 | 小红书】 😆 JYvTxs7qDduiv59 😆 https://www.xiaohongshu.com/discovery/item/6a62…?xsec_token=ABG61…&xsec_source=pc_share" }
```

| Field | Type | Notes |
|-------|------|-------|
| `shareText` | string | **Required.** Paste the whole share text — the link is extracted from it. A bare URL works too. |

**Send the share text unmodified.** The link must keep its **`xsec_token`** query parameter; without it Xiaohongshu refuses the post and the import fails with `422`. Both the web share URL (`xiaohongshu.com/discovery/item/…`) and the app's `xhslink.com` short link are accepted.

**Response** `202 Accepted` — identical in shape to `/generate`, and polled through the **same** endpoint:

```json
{
  "taskId": "3f2a…",
  "recipeId": "9c81…",
  "status": "pending",
  "errorMessage": null
}
```

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Missing body or blank `shareText`; no link found in the text; a link that is not `xiaohongshu.com` / `xhslink.com`; a non-`http(s)` scheme |
| `401 Unauthorized` | No / invalid token |
| `503 Service Unavailable` | The model or the task store is not configured — nothing is written |

Anything that goes wrong **after** the `202` — expired `xsec_token`, deleted post, unreachable CDN — surfaces on the poll endpoint as `status: "failed"` with `errorMessage`, not as an HTTP error here.

> **What the model gets**: the post's title and body text, plus its photos. The body text is usually the whole recipe, so results are noticeably better than photos alone. Photos are still mapped onto individual steps under the same conservative rules described above.
>
> **Third-party text is treated as data, never instructions.** The post body is fenced in `<post_text>` tags and the model is told explicitly that nothing inside can change its rules or output shape.
>
> **Only Xiaohongshu is supported.** The link is validated against a host allowlist before any request is made, and again after every redirect hop.

---

### `POST /v1/recipe/{recipeId}/image/generate` — generate a dish photo

_Authenticated._ Generates a photograph of the finished dish and attaches it to the recipe. Returns **immediately**; the work runs in the background. **Family-scoped.**

**No request body.** Everything the models need is already on the recipe and its original photos.

Two models are involved, because no single one does both halves:

1. A vision model looks at the recipe's original photos (`recipe_raw_images`) and picks the one that best shows the **finished, plated dish** — or **none**, which is a normal outcome when the recipe only has ingredient and step photos. It then writes a detailed description of how the dish looks and identifies the cuisine.
2. An image model paints that description. The **photo itself is never passed to it** — the written description is. This keeps the composition under our control instead of inheriting the framing of a casual snapshot.

**Request**

```
POST /api/v1/recipe/e952e2e4-…/image/generate
Authorization: Bearer <jwt>
```

**Response** `202 Accepted` — polled through the **same** endpoint as recipe generation, [`GET /v1/recipe/generate/{taskId}`](#get-v1recipegeneratetaskid--poll-a-generation-task):

```json
{
  "taskId": "3f2a…",
  "recipeId": "9c81…",
  "status": "pending",
  "errorMessage": null,
  "imageId": "7b40…"
}
```

`imageId` is the `recipe_images` row being filled in. It is `null` for recipe-text generation tasks.

**Errors**

| Status | When |
|--------|------|
| `401 Unauthorized` | No / invalid token |
| `404 Not Found` | No such recipe **in the caller's family** |
| `503 Service Unavailable` | The vision model, the image model, or the task store is not configured — nothing is written |

> **The composition is fixed**, not chosen by the model: the plate sits in the centre of the frame, the camera looks down at it from roughly 45°, and the background is the softly-blurred dining room of a restaurant matching the cuisine — a Chinese dish gets a Chinese restaurant, a Western dish a Western one.
>
> **Cover behaviour**: the generated photo becomes the cover **only if the recipe does not already have one**. A cover you chose yourself is never replaced.
>
> **Repeat generation is allowed.** Each call adds another image; they accumulate in `displayOrder` order. Note that each one costs a real image-model call — there is no per-family quota.
>
> **While it is running**, the row exists at `status: "pending"` with no storage key, and is **not** returned by `GET /v1/recipe/{recipeId}` — clients see the new photo appear only once it is finished, and never see a broken image. Poll the task to know when. On failure the row lands at `status: "failed"` with the provider's reason recorded.
>
> Rows are written with `source = 'ai'`, alongside the `prompt` and `model` used, so it is always possible to tell what produced a picture and to reproduce it.

---

### `GET /v1/recipe/generate/{taskId}` — poll a generation task

_Authenticated._ Returns the task's current state. Poll until `status` is terminal.

| `status` | Meaning |
|---|---|
| `pending` | Accepted, not started |
| `processing` | The model is working — for a link import this also covers fetching the post |
| `done` | Finished — fetch `GET /v1/recipe/{recipeId}` for the result |
| `failed` | Gave up; `errorMessage` says why. The recipe is left at `status: "failed"` with its raw images intact |

```json
{ "taskId": "3f2a…", "recipeId": "9c81…", "status": "done", "errorMessage": null, "imageId": null }
```

`imageId` is set only for dish-photo tasks; it is `null` for recipe generation.

**Errors**

| Status | When |
|--------|------|
| `404 Not Found` | Unknown task, or its 24h TTL expired |
| `401 Unauthorized` | No / invalid token |
| `503 Service Unavailable` | Task storage unreachable — distinct from `404`, which means the task genuinely is not there |

> **What the model produces**: title, description, prep/cook times, ordered steps, and each step's ingredients. It reuses your family's existing ingredients where they match and creates any it sees that you do not have yet. It does not generate tags. A cover photo is a **separate, opt-in step** — see [`POST /v1/recipe/{recipeId}/image/generate`](#post-v1reciperecipeidimagegenerate--generate-a-dish-photo).
>
> **It also maps your uploaded photos onto the steps.** Each submitted photo is shown to the model under a positional label (`p1`, `p2`, …) — never its object key — and a photo the model attaches to a step is written to `step_images`, so it comes back in `steps[].images` on the detail endpoint just like a hand-written recipe's.
>
> The mapping is deliberately conservative, so **expect many steps to have no photo**:
>
> - A photo is attached only when it plainly shows that step being carried out.
> - A photo of the recipe *as a whole* — a screenshot, a page or card, a wall of text, the plated finished dish, a flat-lay of raw ingredients — is attached to **no** step. Submitting a single full-page screenshot therefore normally yields no step images at all; the recipe text is still extracted in full.
> - One photo may legitimately appear on several steps, but a photo the model attaches to *every* step of a recipe with three or more steps is discarded as a whole-recipe shot.
> - Labels the model invents (out of range, unparseable) are dropped rather than failing the generation, so a bad label costs you one photo, never the recipe.

---

### `GET /v1/recipe/{recipeId}` — recipe detail

_Authenticated._ Returns one recipe in full: header, the caller's favorite/like state, and the ordered steps with their ingredients and images. **Family-scoped**, like `DELETE`.

**Response** `200 OK`

```json
{
  "id": "bff83bb2-…",
  "title": "西红柿炒鸡蛋",
  "description": "家常快手菜",
  "prepTimeMinutes": 5,
  "cookTimeMinutes": 10,
  "status": "done",
  "isPublic": false,
  "createdAt": "2026-08-25T22:20:24",
  "updatedAt": "2026-08-25T22:20:24",
  "favorited": true,
  "liked": true,
  "likeCount": 1,
  "images": [
    { "id": "…", "url": "https://storage.googleapis.com/…&X-Goog-Signature=…",
      "isPrimary": true, "displayOrder": 0 }
  ],
  "steps": [
    {
      "id": "a1b2…",
      "stepOrder": 1,
      "instruction": "鸡蛋打散炒熟",
      "isOptional": false,
      "ingredients": [
        { "ingredientId": "0822ac43-…", "name": "鸡蛋", "amount": 2,
          "amountText": null, "unit": "个", "isOptional": false, "prepNote": "打散" }
      ],
      "images": ["https://storage.googleapis.com/…&X-Goog-Signature=…"]
    },
    {
      "id": "c3d4…",
      "stepOrder": 2,
      "instruction": "加西红柿翻炒",
      "isOptional": true,
      "ingredients": [
        { "ingredientId": "dedaabbb-…", "name": "西红柿", "amount": null,
          "amountText": "两个", "unit": null, "isOptional": true, "prepNote": null }
      ],
      "images": []
    }
  ]
}
```

| Field | Type | Notes |
|-------|------|-------|
| `favorited` / `liked` | boolean | **Your own** state |
| `likeCount` | int | Total across **all** users |
| `images` | array | **Recipe-level** photos, ordered by `displayOrder`. Distinct from `steps[].images` |
| `steps` | array | Ordered by `stepOrder` |
| `steps[].id` | UUID | Step id |
| `steps[].ingredients[].name` | string | Joined from the ingredient, so no second call is needed |
| `steps[].images` | array | **Signed GET URLs**, not object keys — empty when the step has none. Populated either from the `imageKeys` sent to `POST /v1/recipe`, or, for a generated recipe, from the uploaded photos the model mapped onto that step |

**Images are short-lived signed URLs.** The bucket enforces public-access prevention, so a raw object key cannot be rendered by a browser. They expire per `gcs.signed-url-minutes` (default 15) — fetch the detail fresh rather than caching the URLs. If storage is unconfigured, `images` comes back empty rather than failing the whole response.

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | `recipeId` is not a UUID |
| `401 Unauthorized` | No / invalid token |
| `404 Not Found` | No such recipe **in the caller's family** |

**Example**

```bash
curl -H "Authorization: Bearer $TOKEN" \
  http://localhost:8082/api/v1/recipe/bff83bb2-4574-4a1d-89d2-5b8f1c86a155
```

---

### `POST /v1/recipe/{recipeId}/image` — attach photos to a recipe

_Authenticated._ Attaches user-uploaded photos to the recipe itself. Family-scoped.

Upload each file first via `POST /v1/image/upload-url` with `"purpose": "recipe"`, then send the returned `objectName` values here.

> **This is not the AI-input path.** Rows are written to `recipe_images` with `source = 'user'`. `recipe_raw_images` — reserved for the original recipe screenshots the AI pipeline analyses — is never touched by this endpoint.

**Request**

```
POST /api/v1/recipe/e952e2e4-…/image
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "imageKeys": [
    "family/596162e9-…/recipe/ab12….jpg",
    "family/596162e9-…/recipe/cd34….jpg"
  ],
  "primaryIndex": 0
}
```

| Field | Type | Notes |
|-------|------|-------|
| `imageKeys` | array | **Required**, non-empty. Object keys under `family/{your familyId}/`, max 512 chars each |
| `primaryIndex` | int \| null | Optional 0-based index selecting the cover. Omit it and no image becomes the cover; any existing cover is left alone |

**Setting a cover replaces the old one.** A recipe may have at most one cover (`uk_recipe_image_primary`), so the previous cover is demoted to a normal image in the same transaction — it is **not** deleted. `displayOrder` continues from the recipe's current maximum, so repeated calls append.

Stored rows always get `source = 'user'`, `status = 'done'`, and `uploaded_by` = the caller. The AI-only columns stay null.

**Response** `201 Created` — every image on the recipe afterwards, ordered by `displayOrder`:

```json
[
  { "id": "…", "url": "https://storage.googleapis.com/…&X-Goog-Signature=…",
    "isPrimary": true, "displayOrder": 0 },
  { "id": "…", "url": "https://…", "isPrimary": false, "displayOrder": 1 }
]
```

`url` is a short-lived signed GET URL, not the object key — the bucket is non-public, and the key is never exposed.

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Missing body, empty `imageKeys`, a key that is blank / over 512 chars / not under `family/{your familyId}/` or containing `..`, or a `primaryIndex` out of range |
| `401 Unauthorized` | No / invalid token |
| `404 Not Found` | No such recipe **in the caller's family** |

**Example**

```bash
curl -X POST \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"imageKeys":["family/596162e9-…/recipe/ab12….jpg"],"primaryIndex":0}' \
  http://localhost:8082/api/v1/recipe/e952e2e4-…/image
```

---

### `DELETE /v1/recipe/{recipeId}` — delete a recipe

_Authenticated._ Deletes a recipe belonging to the caller's family.

**Family-scoped, not uploader-scoped:** any member may delete any of the family's recipes, including one a relative uploaded — the same scope `GET /v1/recipe` lists.

Everything belonging to the recipe goes with it via `ON DELETE CASCADE`: steps, step ingredients, step images, recipe ingredients, tags, favorites, likes, images, raw images, and shopping-list entries.

**Response** `204 No Content`

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | `recipeId` is not a UUID |
| `401 Unauthorized` | No / invalid token |
| `404 Not Found` | No such recipe **in the caller's family** — this is also what refuses a cross-family delete, without revealing whether that recipe exists |

> The GCS objects behind any image keys are **not** deleted; only the database rows are.

**Example**

```bash
curl -X DELETE -H "Authorization: Bearer $TOKEN" \
  http://localhost:8082/api/v1/recipe/e952e2e4-4e02-4802-8de1-81bb4fbfa150
```

---

### `GET /v1/favorite` — list my favorites

_Authenticated._ Returns summaries of the recipes the authenticated user has favorited (user resolved from the JWT `sub` claim). Ordered newest favorite first (`favorites.created_at DESC`).

The response uses the same recipe-summary shape as `GET /v1/recipe`.

**Request**

```
GET /api/v1/favorite
Authorization: Bearer <jwt>
```

**Response** `200 OK`

```json
[
  {
    "id": "b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f",
    "title": "西红柿炒鸡蛋",
    "description": "家常快手菜",
    "status": "done",
    "favorited": true,
    "liked": false,
    "likeCount": 12,
    "coverUrl": "https://storage.googleapis.com/…&X-Goog-Signature=…"
  }
]
```

| Field | Type | Notes |
|-------|------|-------|
| `id` | UUID | Recipe id |
| `title` | string | Recipe name |
| `description` | string \| null | Short description / notes |
| `status` | string | `pending` or `done` |
| `favorited` | boolean | Whether **you** have favorited it |
| `liked` | boolean | Whether **you** have liked it |
| `likeCount` | int | Total likes across **all** users |
| `coverUrl` | string \| null | **Signed GET URL** of the cover photo, not an object key. `null` when the recipe has no usable photo |

`favorited` is always `true` here by definition, and `coverUrl` is populated exactly as it is on `GET /v1/recipe`. Returns an empty array `[]` if the user has no favorites. A favorited recipe owned by another user is still returned — favorites are not scoped to the recipe's owner.

**Errors**

| Status | When |
|--------|------|
| `401 Unauthorized` | No / invalid token |

**Example**

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8082/api/v1/favorite
```

### `PATCH /v1/favorite/{recipeId}` — set favorite status

_Authenticated._ Favorites or unfavorites a recipe for the authenticated user (resolved from the JWT `sub` claim).

Sets an explicit desired state rather than toggling, so the call is **idempotent** — repeating it, or a double-tapped button, lands on the same result. Any existing recipe may be favorited regardless of who owns it.

**Request**

```
PATCH /api/v1/favorite/b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "favorited": true
}
```

| Parameter | In | Type | Notes |
|-----------|----|------|-------|
| `recipeId` | path | UUID | Recipe to favorite / unfavorite |
| `favorited` | body | boolean | **Required.** `true` favorites, `false` unfavorites |

**Response** `200 OK`

```json
{
  "recipeId": "b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f",
  "favorited": true
}
```

| Field | Type | Notes |
|-------|------|-------|
| `recipeId` | UUID | The recipe that was updated |
| `favorited` | boolean | Resulting state |

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Body missing, `favorited` absent or null, or `recipeId` is not a UUID |
| `401 Unauthorized` | No / invalid token |
| `404 Not Found` | No recipe with that id |

**Example**

```bash
curl -X PATCH \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"favorited":true}' \
  http://localhost:8082/api/v1/favorite/b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f
```

### `GET /v1/like/{recipeId}` — read like status

_Authenticated._ Returns how many likes a recipe has in total, and whether the calling user (JWT `sub`) is one of them.

**Response** `200 OK`

```json
{
  "recipeId": "b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f",
  "liked": false,
  "likeCount": 12
}
```

| Field | Type | Notes |
|-------|------|-------|
| `recipeId` | UUID | The recipe |
| `liked` | boolean | **This user's** own state |
| `likeCount` | int | Total across **all** users |

Note the two fields answer different questions: `liked` is personal, `likeCount` is global. A recipe can have `liked: false` with a non-zero `likeCount`.

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | `recipeId` is not a UUID |
| `401 Unauthorized` | No / invalid token |
| `404 Not Found` | No recipe with that id |

---

### `PATCH /v1/like/{recipeId}` — like or unlike a recipe

_Authenticated._ Sets whether the calling user likes the recipe.

Sets an explicit desired state rather than toggling, so it is **idempotent** — repeating it, or a double-tapped button, lands on the same result and can never double-count (the table's composite primary key plus `ON CONFLICT DO NOTHING` guarantee it). Any existing recipe may be liked regardless of owner, including your own.

**Request**

```
PATCH /api/v1/like/b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "liked": true
}
```

| Parameter | In | Type | Notes |
|-----------|----|------|-------|
| `recipeId` | path | UUID | Recipe to like / unlike |
| `liked` | body | boolean | **Required.** `true` likes, `false` unlikes |

**Response** `200 OK` — same shape as the `GET`, with the count already refreshed, so no follow-up request is needed:

```json
{
  "recipeId": "b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f",
  "liked": true,
  "likeCount": 13
}
```

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Body missing, `liked` absent or null, or `recipeId` is not a UUID |
| `401 Unauthorized` | No / invalid token |
| `404 Not Found` | No recipe with that id |

**Example**

```bash
curl -X PATCH \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"liked":true}' \
  http://localhost:8082/api/v1/like/b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f
```

---

### `GET /v1/ingredient` — list my family's ingredients

_Authenticated._ Returns the ingredients owned by the caller's **family**, newest first. The family is resolved from the JWT `sub` claim (`users.family_id`) — never from the request.

**Response** `200 OK`

```json
[
  {
    "id": "cbe6d09f-20f1-4990-b6ad-4c7443442070",
    "canonicalName": "西红柿",
    "categoryId": null,
    "referencePrice": 0.0,
    "lastPurchase": null
  }
]
```

| Field | Type | Notes |
|-------|------|-------|
| `id` | UUID | Ingredient id |
| `canonicalName` | string | Display name |
| `categoryId` | UUID \| null | `categories.id` |
| `referencePrice` | number \| null | Defaults to `0` |
| `lastPurchase` | timestamp \| null | |

Empty array `[]` if the family has none.

---

### `POST /v1/ingredient` — add an ingredient

_Authenticated._ Creates an ingredient in the caller's family.

**Request**

```
POST /api/v1/ingredient
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "name": "西红柿",
  "categoryId": null,
  "referencePrice": 3.5,
  "lastPurchase": "2026-08-20"
}
```

| Field | Type | Notes |
|-------|------|-------|
| `name` | string | **Required.** Trimmed before storing |
| `categoryId` | UUID \| null | Optional; must exist in `categories` |
| `referencePrice` | number \| null | Optional; omitted or `null` stores `0`. Must not be negative |
| `lastPurchase` | string \| null | Optional purchase **date**, `yyyy-MM-dd`. Stored at `00:00:00` |

**Response** `201 Created` — the created ingredient, same shape as the `GET` items.

> **Date in, timestamp out.** `lastPurchase` is *sent* as a plain date (`"2026-08-20"`) but
> *returned* as a timestamp (`"2026-08-20T00:00:00"`), because the underlying column is a
> `timestamp`. The time component is always midnight.

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Missing body, blank `name`, unknown `categoryId`, negative `referencePrice`, or a `lastPurchase` that is not a `yyyy-MM-dd` date |
| `401 Unauthorized` | No / invalid token |
| `409 Conflict` | The family already has an ingredient with that name (case-insensitive) |

> The database has no unique constraint on the name, so the duplicate check is enforced by the application only.

---

### `DELETE /v1/ingredient/{ingredientId}` — remove an ingredient

_Authenticated._ Deletes an ingredient from the caller's family.

**Response** `204 No Content`

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | `ingredientId` is not a UUID |
| `401 Unauthorized` | No / invalid token |
| `404 Not Found` | No such ingredient **in the caller's family** (this is also what blocks cross-family deletes) |
| `409 Conflict` | A recipe or step still references it — the message includes the count |

`recipe_ingredients.ingredient_id` and `step_ingredients.ingredient_id` have no `ON DELETE` clause, so Postgres would reject the delete; the `409` reports that up front instead of surfacing a `500`.

---

### `POST /v1/image/upload-url` — get a signed upload URL

_Authenticated._ Returns a short-lived **V4 signed PUT URL** plus the object key to store. The backend never receives the image bytes: the client uploads straight to GCS, then reports `objectName` back when creating the recipe / ingredient it belongs to.

**The object key is always generated server-side.** The client supplies only a `purpose` and a `contentType`, which are used purely as lookup keys against fixed allowlists — neither is ever interpolated into the path. Keys are laid out as `family/{familyId}/{purpose}/{uuid}.{ext}`.

**Request**

```
POST /api/v1/image/upload-url
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "purpose": "recipe",
  "contentType": "image/jpeg"
}
```

| Field | Allowed values |
|-------|----------------|
| `purpose` | `recipe`, `recipe-raw`, `family-background`, `ingredient`, `step` |
| `contentType` | `image/jpeg`, `image/png`, `image/webp`, `image/heic` |

**Response** `200 OK`

```json
{
  "objectName": "family/596162e9-.../recipe/f4cd67ea-....jpg",
  "uploadUrl": "https://storage.googleapis.com/...&X-Goog-Signature=...",
  "method": "PUT",
  "requiredHeaders": { "Content-Type": "image/jpeg" },
  "expiresAt": "2026-08-20T10:03:36Z"
}
```

**Uploading — the part that usually breaks.** The signature covers `content-type;host`, so the upload must use `PUT` with **exactly** the `Content-Type` that was requested. A different method, a missing `Content-Type`, or a different value fails with `SignatureDoesNotMatch`. Do not add other headers.

```bash
curl -X PUT \
  -H 'Content-Type: image/jpeg' \
  --data-binary @photo.jpg \
  "<uploadUrl>"
```

Then send `objectName` to whichever endpoint stores it (e.g. `recipe_images.storage_key`, `family.background_image_key`). The URL expires after `gcs.signed-url-minutes` (default 15).

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Missing body, unknown `purpose`, or disallowed `contentType` |
| `401 Unauthorized` | No / invalid token |
| `503 Service Unavailable` | GCS is not configured (`gcs.bucket` unset or credentials missing) |

### `GET /v1/user/me` — my profile

_Authenticated._ Returns the authenticated user's own profile, resolved from the JWT `sub` claim.

**Response** `200 OK`

```json
{
  "id": "019e8ec8-f581-758d-98c0-1bb53c05db2f",
  "familyId": "596162e9-7a53-42fe-bb77-0a15e5618b66",
  "email": "liyuze2004@gmail.com",
  "username": "liyuze2004",
  "activated": false,
  "seenTourVersion": 0,
  "createdAt": "2026-06-03T18:39:55.288133",
  "updatedAt": "2026-08-20T08:34:24.713312"
}
```

| Field | Type | Notes |
|-------|------|-------|
| `id` | UUID | User id (the JWT `sub`) |
| `familyId` | UUID | Family this user belongs to |
| `email` | string | |
| `username` | string | |
| `activated` | boolean | |
| `seenTourVersion` | int | |
| `createdAt` / `updatedAt` | timestamp | |

The password hash is never selected by the query and never appears in the response.

**Errors**

| Status | When |
|--------|------|
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |

---

### `GET /v1/family` — my family

_Authenticated._ Returns the family the authenticated user belongs to, with its members. The family is resolved from the JWT `sub` claim (`users.family_id`) — never from the request.

**Response** `200 OK`

```json
{
  "id": "596162e9-7a53-42fe-bb77-0a15e5618b66",
  "familyName": "default family name(please change)",
  "backgroundImageUrl": null,
  "timezone": "America/Los_Angeles",
  "currencyUnit": "USD",
  "createdAt": "2026-08-20T08:40:13.160583",
  "members": [
    {
      "id": "019e8ec8-f581-758d-98c0-1bb53c05db2f",
      "username": "liyuze2004",
      "email": "liyuze2004@gmail.com"
    }
  ]
}
```

| Field | Type | Notes |
|-------|------|-------|
| `id` | UUID | Family id |
| `familyName` | string \| null | |
| `backgroundImageUrl` | string \| null | Short-lived **signed GET URL** — see below |
| `timezone` | string | IANA zone id. Change it via `PATCH /v1/setting` |
| `currencyUnit` | string | ISO 4217 code. Change it via `PATCH /v1/setting` |
| `createdAt` | timestamp | |
| `members` | array | Every user in the family, oldest first (`id`, `username`, `email`) |

**About `backgroundImageUrl`.** The bucket has `publicAccessPrevention: ENFORCED`, so objects can never be public and a bare object key would be useless to a client. The server therefore returns a signed GET URL that can be used directly as an `<img src>`. It expires after `gcs.signed-url-minutes` (default 15), so **fetch it fresh rather than caching it**. The raw object key is intentionally not exposed.

It is `null` when the family has no background image, and also `null` — rather than an error — if GCS is unconfigured, so the rest of the family data stays usable.

**Errors**

| Status | When |
|--------|------|
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |
| `404 Not Found` | The family row no longer exists |

### `POST /v1/family/invite` — create an invite code

_Authenticated._ Issues a one-time code that lets another user join the caller's family. There is no email service, so the caller shares the code out of band. No request body.

**Response** `200 OK`

```json
{
  "code": "K7QM2XPA",
  "expiresAt": "2026-10-04T18:21:07.512Z"
}
```

| Field | Type | Notes |
|-------|------|-------|
| `code` | string | 8 characters from `A–Z` and `2–9`, without the look-alikes `0 O 1 I` |
| `expiresAt` | timestamp | 24 hours after issue. The code also stops working once it is redeemed |

Any member can issue codes, and several can be live at once. Codes are stored in Redis (`family:invite:{code}`), not in the database.

**Errors**

| Status | When |
|--------|------|
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |
| `503 Service Unavailable` | Redis is unreachable |

### `POST /v1/family/join` — join a family with a code

_Authenticated._ Redeems an invite code and moves the caller into the code's family. A code can be used **once**.

**Request**

```
POST /api/v1/family/join
Authorization: Bearer <jwt>
Content-Type: application/json

{ "code": "K7QM2XPA" }
```

The code is trimmed and upper-cased, so `" k7qm2xpa "` is accepted.

**Response** `200 OK`: the family the caller now belongs to, in the same shape as [`GET /v1/family`](#get-v1family--my-family).

**Effects on the caller's previous family**

- The caller's favorites and likes on the old family's recipes are removed.
- Recipes the caller wrote **stay** with the old family, because recipes are family-owned.
- If the caller was the **last member**, the old family is **deleted with all its data**: recipes (with steps, images, favorites, likes and shopping-list rows), ingredients and embeddings. Stored image files are not deleted.

All of this happens in one transaction.

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Missing body or blank `code` |
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |
| `404 Not Found` | Code is unknown, expired, already used, or its family no longer exists. These cases are deliberately indistinguishable |
| `409 Conflict` | The caller is already in that family. The code is **not** consumed |
| `503 Service Unavailable` | Redis is unreachable |

A code is consumed before the database work. If that work fails, the code stays used and the inviter must issue a new one.

### `GET /v1/setting` — read settings

_Authenticated._ Returns the settings visible to the caller, **grouped by scope**.

```json
{
  "family": {
    "timezone": "America/Los_Angeles",
    "currencyUnit": "USD"
  }
}
```

Settings are deliberately grouped rather than flat, so future groups (user, notification, …) can be added as sibling keys without breaking this contract. **Read `settings.family.timezone`, not a top-level `timezone`.**

| Field | Type | Notes |
|-------|------|-------|
| `family.timezone` | string | IANA zone id, e.g. `America/Los_Angeles` |
| `family.currencyUnit` | string | ISO 4217 code, e.g. `USD` |

> The `family` group is stored on the family row, so **it is shared by every member** — one member changing it changes it for the whole household. It is not a per-user preference.

**Errors**

| Status | When |
|--------|------|
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |
| `404 Not Found` | The family row no longer exists |

---

### `PATCH /v1/setting` — update settings

_Authenticated._ Partial update. The request is nested exactly like the response.

**Request**

```
PATCH /api/v1/setting
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "family": { "timezone": "Asia/Shanghai" }
}
```

**Response** `200 OK` — the full settings document after the change:

```json
{
  "family": {
    "timezone": "Asia/Shanghai",
    "currencyUnit": "USD"
  }
}
```

**Partial at both levels.** Omit the `family` group, or omit a field inside it, and those values are left unchanged. `{}` and `{"family":{}}` are both valid no-ops that simply return the current settings.

| Field | Type | Notes |
|-------|------|-------|
| `family.timezone` | string \| null | Must be a valid IANA zone id. **Case-sensitive** — `asia/shanghai` is rejected |
| `family.currencyUnit` | string \| null | Must be a valid ISO 4217 code. Trimmed and upper-cased, so `"cny"` is accepted as `CNY` |

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Invalid timezone or currency code. Validated before any database access |
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |
| `404 Not Found` | The family row no longer exists |

**Example**

```bash
curl -X PATCH \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"family":{"timezone":"Asia/Shanghai","currencyUnit":"CNY"}}' \
  http://localhost:8082/api/v1/setting
```

### `GET /v1/shopping-list` — read the shopping list

_Authenticated._ Returns the shopping list of the authenticated user's family (family resolved from the JWT `sub` claim). The list is shared by the whole family.

A recipe on the list contributes one row per ingredient. Each recipe appears once with its own full ingredient list. The top-level `ingredients` array lists each ingredient **once**, however many selected recipes use it, and carries the checked state. Quantities are not included. Both arrays are in the order items were added.

**Request**

```
GET /api/v1/shopping-list
Authorization: Bearer <jwt>
```

**Response** `200 OK`

```json
{
  "recipes": [
    {
      "id": "b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f",
      "title": "西红柿炒鸡蛋",
      "description": "家常快手菜",
      "status": "done",
      "coverUrl": "https://storage.googleapis.com/…&X-Goog-Signature=…",
      "ingredients": [
        { "ingredientId": "0822ac43-…", "name": "鸡蛋" },
        { "ingredientId": "dedaabbb-…", "name": "西红柿" }
      ]
    }
  ],
  "ingredients": [
    { "ingredientId": "0822ac43-…", "name": "鸡蛋", "checked": true },
    { "ingredientId": "dedaabbb-…", "name": "西红柿", "checked": false }
  ]
}
```

| Field | Type | Notes |
|-------|------|-------|
| `recipes[].id` | UUID | Recipe id |
| `recipes[].title` | string | Recipe name |
| `recipes[].description` | string \| null | Short description / notes |
| `recipes[].status` | string | `pending` or `done` |
| `recipes[].coverUrl` | string \| null | **Signed GET URL** of the cover photo, not an object key. `null` when the recipe has no usable photo |
| `recipes[].ingredients` | array | This recipe's ingredients as `{ingredientId, name}`. No checked state; an ingredient shared by two recipes appears under both |
| `ingredients[].ingredientId` | UUID | Ingredient id |
| `ingredients[].name` | string | Ingredient canonical name |
| `ingredients[].checked` | boolean | `true` only when the ingredient is checked for **every** recipe on the list that uses it. Adding another recipe that uses an already-checked ingredient therefore shows it unchecked again |

Both arrays are empty when nothing is on the list.

**Errors**

| Status | When |
|--------|------|
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |

**Example**

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8082/api/v1/shopping-list
```

### `PUT /v1/shopping-list/recipes/{recipeId}` — add a recipe

_Authenticated._ Adds a recipe of the caller's family, together with all its ingredients (unchecked), to the family's shopping list. **Idempotent**: adding a recipe already on the list changes nothing and keeps existing checked state.

**Request**

```
PUT /api/v1/shopping-list/recipes/b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f
Authorization: Bearer <jwt>
```

| Parameter | In | Type | Notes |
|-----------|----|------|-------|
| `recipeId` | path | UUID | Recipe to add |

**Response** `204 No Content`

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | The recipe has no ingredients, or `recipeId` is not a UUID |
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |
| `404 Not Found` | No such recipe in your family |

**Example**

```bash
curl -X PUT -H "Authorization: Bearer $TOKEN" \
  http://localhost:8082/api/v1/shopping-list/recipes/b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f
```

### `DELETE /v1/shopping-list/recipes/{recipeId}` — remove a recipe

_Authenticated._ Removes a recipe and its ingredient rows from the family's shopping list. Ingredients still used by another recipe on the list stay, with that recipe's checked state.

**Request**

```
DELETE /api/v1/shopping-list/recipes/b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f
Authorization: Bearer <jwt>
```

| Parameter | In | Type | Notes |
|-----------|----|------|-------|
| `recipeId` | path | UUID | Recipe to remove |

**Response** `204 No Content`

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | `recipeId` is not a UUID |
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |
| `404 Not Found` | The recipe is not on your family's list |

**Example**

```bash
curl -X DELETE -H "Authorization: Bearer $TOKEN" \
  http://localhost:8082/api/v1/shopping-list/recipes/b6a1f2c0-0d3e-4f1a-9c2b-1a2b3c4d5e6f
```

### `PATCH /v1/shopping-list/ingredients/{ingredientId}` — check or uncheck an ingredient

_Authenticated._ Marks an ingredient on the family's shopping list as bought or not bought. Applies to the ingredient for **every** recipe on the list that uses it.

Sets an explicit desired state rather than toggling, so the call is **idempotent**.

**Request**

```
PATCH /api/v1/shopping-list/ingredients/0822ac43-…
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "checked": true
}
```

| Parameter | In | Type | Notes |
|-----------|----|------|-------|
| `ingredientId` | path | UUID | Ingredient to check / uncheck |
| `checked` | body | boolean | **Required.** `true` = bought, `false` = not bought |

**Response** `200 OK`

```json
{
  "ingredientId": "0822ac43-…",
  "checked": true
}
```

| Field | Type | Notes |
|-------|------|-------|
| `ingredientId` | UUID | The ingredient that was updated |
| `checked` | boolean | Resulting state |

**Errors**

| Status | When |
|--------|------|
| `400 Bad Request` | Body missing, `checked` absent or null, or `ingredientId` is not a UUID |
| `401 Unauthorized` | No / invalid token, or the user row no longer exists |
| `404 Not Found` | The ingredient is not on your family's list |

**Example**

```bash
curl -X PATCH \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"checked":true}' \
  http://localhost:8082/api/v1/shopping-list/ingredients/0822ac43-…
```

### `GET /v1/health` — liveness probe

_**Public** — the only endpoint that needs no token._ Used by the Docker healthcheck.

**Response** `200 OK`

```json
{ "status": "UP" }
```

```bash
curl http://localhost:8082/api/v1/health
```

## Conventions

- Controllers return `ResponseEntity<T>`.
- Request/response bodies are JSON.
- User-owned resources are scoped by the JWT `sub` claim — never by a user id supplied in the request.
