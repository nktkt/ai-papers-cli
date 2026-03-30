# AI Papers CLI

A command-line tool written in Clojure to fetch and search AI/ML research papers from [Hugging Face](https://huggingface.co/papers) and [arXiv](https://arxiv.org/).

## Features

- **Multi-source** — Fetch from Hugging Face and arXiv in a single command
- **Keyword search** — Search across both sources simultaneously
- **Paper lookup** — Retrieve details for any paper by arXiv ID
- **Multiple output formats** — Table (with color), JSON, and EDN
- **Category filtering** — Target specific arXiv categories (cs.AI, cs.CL, cs.CV, etc.)
- **Local caching** — Automatic TTL-based cache to avoid redundant API calls and rate limits
- **Robust networking** — Retry logic, configurable timeouts, and graceful error handling

## Prerequisites

- Java 21+
- [Clojure CLI](https://clojure.org/guides/install_clojure)

## Quick Start

```bash
# Show today's trending papers
clj -M:run daily

# Search both sources
clj -M:run search "large language model"

# Get JSON output for scripting
clj -M:run daily --limit 5 --format json
```

## Commands

| Command | Description |
|---|---|
| `daily` | Trending papers from Hugging Face |
| `search <query>` | Search both Hugging Face and arXiv by keyword |
| `arxiv` | Recent AI/ML papers from arXiv |
| `all` | Combined results from all sources |
| `paper <id>` | Fetch details for a specific paper by arXiv ID |
| `categories` | List available arXiv AI/ML categories |
| `clear-cache` | Clear the local cache |
| `help` | Show usage information |

## Options

| Option | Default | Description |
|---|---|---|
| `--limit N` | `10` | Number of papers to retrieve |
| `--format TYPE` | `table` | Output format: `table`, `json`, `edn` |
| `--category CAT` | `cs.AI` | arXiv category filter (e.g. `cs.CL`, `cs.CV`) |
| `--no-color` | | Disable colored terminal output |
| `--no-cache` | | Bypass local cache |

## Examples

```bash
# Trending papers with upvote counts
clj -M:run daily --limit 10

# Search NLP papers specifically
clj -M:run search "attention mechanism" --category cs.CL

# Export to JSON for downstream processing
clj -M:run all --limit 20 --format json > papers.json

# Export to EDN for Clojure consumption
clj -M:run arxiv --format edn > papers.edn

# Look up a specific paper
clj -M:run paper 2301.07041

# List available categories
clj -M:run categories

# Clear cached results
clj -M:run clear-cache
```

## Architecture

```
src/ai_papers/
├── core.clj          # CLI entry point, argument parsing, command dispatch
├── huggingface.clj   # Hugging Face Papers API client
├── arxiv.clj         # arXiv Atom API client with XML parsing
├── http.clj          # Shared HTTP client with retry, timeout, error handling
├── format.clj        # Output formatting (table/JSON/EDN, ANSI colors)
└── cache.clj         # TTL-based file cache (~/.cache/ai-papers-cli/)
```

## Data Sources

- **Hugging Face** — Daily curated papers via `/api/daily_papers`, keyword search via `/api/papers/search`, and paper details via `/api/papers/{id}`
- **arXiv** — Query API (`export.arxiv.org`) with support for category filtering, date sorting, and pagination. Default categories: `cs.AI`, `cs.LG`

## Rate Limits

The arXiv API enforces strict rate limits. This tool mitigates this by:
- Caching responses locally (default 30-minute TTL)
- Automatic retry with backoff on HTTP 429
- Inserting delays between multi-category requests

If you still encounter rate limiting, wait a few minutes or use `--category` to query a single category.

## License

MIT
