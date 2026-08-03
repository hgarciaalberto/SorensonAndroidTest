# Android Live Coding Exercise · Video Catalog

You will build a small Android application during the interview, on your own machine, sharing your screen.

This exercise focuses on two things: how effectively you work with an AI agent such as Cursor or Claude Code, and whether you understand the Android platform well enough to guide it and to notice when it is going down the wrong path.

**Duration:** 60 minutes. We will reserve the last 10 to talk through what you built.

We do not expect a finished application. If time runs short, prioritize and tell us what you would do next: an unfinished project built with judgment is worth more than a complete one built carelessly.

To make the most of the hour, you may arrive with a brand-new empty Android Studio project already created, as long as no code has been written on top of it.

## The problem

Build an Android application that shows a catalog of videos retrieved from a public API and lets the user play any of them.

**Catalog.** A list showing each video's thumbnail, duration and author.

**Detail.** Selecting an item opens its detail view with the video's metadata and its playback.

**Playback.** The video must play inside the application.

**States.** Loading, and error with a way to retry.

If you finish early: text search over the catalog, and loading more results as the user scrolls.

## The API

Use the Pexels video API.

- List: `GET https://api.pexels.com/v1/videos/popular?page=1&per_page=20`
- Search: `GET https://api.pexels.com/v1/videos/search?query=nature&page=1`
- Detail: `GET https://api.pexels.com/v1/videos/videos/{id}`

### API key

We provide a working key so you do not spend time creating an account. It goes in the `Authorization` header of every request.

> **Note:** the key was redacted from this tracked copy of the brief and moved to `local.properties`
> (gitignored). `ApiKeyNotCommittedTest` fails the build if any key is ever committed again.

```text
<REDACTED — see local.properties, which is gitignored>
```

### Response structure

**List** and **Search** return the same paginated wrapper (example trimmed to one video):

```json
{
  "page": 1,
  "per_page": 20,
  "videos": [
    {
      "id": 6963395,
      "width": 1080,
      "height": 1920,
      "duration": 7,
      "full_res": null,
      "tags": [],
      "url": "https://www.pexels.com/video/a-person-holding-a-eucalyptus-plant-with-soil-6963395/",
      "image": "https://images.pexels.com/videos/6963395/eco-friendly-environment-environmentally-friendly-mothernature-6963395.jpeg?auto=compress&cs=tinysrgb&fit=crop&h=1200&w=630",
      "avg_color": null,
      "user": {
        "id": 3716105,
        "name": "Cup of  Couple",
        "url": "https://www.pexels.com/@cup-of-couple"
      },
      "video_files": [
        {
          "id": 10253111,
          "quality": "sd",
          "file_type": "video/mp4",
          "width": 540,
          "height": 960,
          "fps": 25.0,
          "link": "https://videos.pexels.com/video-files/6963395/6963395-sd_540_960_25fps.mp4",
          "size": 1275312
        },
        {
          "id": 10253142,
          "quality": "hd",
          "file_type": "video/mp4",
          "width": 1080,
          "height": 1920,
          "fps": 25.0,
          "link": "https://videos.pexels.com/video-files/6963395/6963395-hd_1080_1920_25fps.mp4",
          "size": 4214061
        }
      ],
      "video_pictures": [
        {
          "id": 5475995,
          "nr": 0,
          "picture": "https://images.pexels.com/videos/6963395/pictures/preview-0.jpeg"
        }
      ]
    }
  ],
  "total_results": 8000,
  "next_page": "https://api.pexels.com/v1/v1/videos/popular?page=2&per_page=20",
  "url": "https://api.pexels.com/videos/"
}
```

**Detail** returns the plain video object with no wrapper, with the same shape as the items inside `videos`.

Facts observed from real responses, so you don't have to discover them during the session:

- Each video carries between 3 and 7 `video_files`: the same content in several qualities (`sd`, `hd`, `uhd`), always `video/mp4`.
- `full_res` and `avg_color` come as `null`, and `tags` comes as `[]`.
- `next_page` comes malformed from the API (a duplicated `/v1/v1/` segment). Paginate with the `page` parameter instead.
- Search without `per_page` defaults to 15 results per page.

**Errors** return JSON with `status` and `code`:

```json
{ "status": 401, "code": "Unauthorized", "message": "Invalid API key" }
```

```json
{ "status": 404, "code": "Not Found" }
```

```json
{ "status": 400, "code": "No query param given" }
```

## What we evaluate

The strongest performances show judgment across these four areas, listed by weight:

1. **Effective use of AI agents.** What you delegate to them, how you review what they produce, and how you correct them when they head down the wrong path.
2. **Stack currency and coherence.** How modern the technologies you choose are, and how well they work together.
3. **Project organization.** How you separate responsibilities, and how well those boundaries would hold as the app grows.
4. **Unit tests.** What you decide to cover, and how you cover it.

We also pay attention to how you work: how you approach the problem and how you verify behavior.

Above everything else we value decisions you can justify. A smaller scope, well resolved and well explained, is worth more than a complete one with no reasoning behind it.

## Wrap-up

In the last 10 minutes we will walk through the code together and discuss the decisions you made and what you would do with more time.
