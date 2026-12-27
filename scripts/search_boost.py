from pathlib import PurePosixPath

from mkdocs.plugins import event_priority


@event_priority(100)
def on_page_markdown(markdown, page, **kwargs):
    if PurePosixPath(page.file.src_uri).name == "concepts.md":
        page.meta.setdefault("search", {}).setdefault("boost", 2)
    return markdown
