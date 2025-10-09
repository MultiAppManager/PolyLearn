"""Deprecated helper: unlabeled data is no longer supported by PolyLearn."""

import sys


def main() -> None:
    sys.stderr.write(
        "Unlabeled dataset generation has been removed. "
        "PolyLearn now requires fully labelled data for all workflows.\n"
    )
    sys.exit(1)


if __name__ == "__main__":
    main()
