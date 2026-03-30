# AI Papers CLI

A command-line tool written in Clojure to fetch and search AI/ML research papers from [Hugging Face](https://huggingface.co/papers) and [arXiv](https://arxiv.org/).

## Prerequisites

- Java 21+
- [Clojure CLI](https://clojure.org/guides/install_clojure)

## Usage

```bash
# Show today's trending papers from Hugging Face
clj -M:run daily

# Search both sources by keyword
clj -M:run search "large language model"

# Fetch recent AI/ML papers from arXiv
clj -M:run arxiv

# Limit the number of results
clj -M:run daily --limit 5
clj -M:run search "diffusion model" --limit 10
```

## Commands

| Command | Description |
|---|---|
| `daily` | Fetch today's curated papers from Hugging Face |
| `search <query>` | Search both Hugging Face and arXiv by keyword |
| `arxiv` | Fetch the latest AI/ML papers from arXiv |

## Options

| Option | Default | Description |
|---|---|---|
| `--limit N` | 10 | Number of papers to retrieve |

## Data Sources

- **Hugging Face** — Uses the [Papers API](https://huggingface.co/api/daily_papers) for daily curated papers and keyword search
- **arXiv** — Uses the [arXiv API](https://arxiv.org/help/api/) to query papers in `cs.AI` and `cs.LG` categories

## Project Structure

```
├── deps.edn                     # Dependencies (clj-http, cheshire, data.xml)
└── src/ai_papers/
    ├── core.clj                 # CLI entry point and output formatting
    ├── huggingface.clj          # Hugging Face API client
    └── arxiv.clj                # arXiv API client
```

## Note

The arXiv API enforces strict rate limits. If you encounter HTTP 429 errors, wait a few minutes before retrying.

## License

MIT
