# Contribution Guidelines

Thank you for your interest in contributing to Homestead! Whether you are fixing a bug, improving the documentation, or adding a feature, your help keeps the project moving. Please follow these guidelines to keep the codebase consistent and reviews smooth.

## Using AI

AI tools are allowed only under the conditions in our [AI Policy](./AI_POLICY.md). Read it before you start.

## Code Style

Matching the project style keeps diffs readable and lets reviewers focus on behavior instead of formatting.

- Indent with **4 spaces** per level.
- Use the **[K&R brace style](https://en.wikipedia.org/wiki/Indentation_style#K&R)**: opening braces go on the same line as the statement, closing braces on their own line.
- Put spaces around operators (`a = b + c`, not `a=b+c`).
- Put a space after keywords such as `if`, `for`, and `while`.
- Leave one blank line between methods and between logical blocks of code.

```java
if (player != null) {
    int total = base + bonus;
}
```

## Pull Requests

### 1. Prepare your branch

1. Fork the repository and sync your fork.
2. Base your work on the active development branch if one exists (for example, `dev-5.1.0.0`). Otherwise, use `main`.

### 2. Make your changes

- Follow the code style above.
- Keep commits **small and logical**.
- Write commit messages using **[Conventional Commits](https://www.conventionalcommits.org/)**, such as `fix: prevent duplicate region names`. Avoid vague messages like "fixed stuff".

### 3. Test

Build the plugin, run it on a Minecraft test server, and confirm your changes behave as expected. Check the console for errors and warnings.

### 4. Submit

Open your pull request against the branch you started from, with a **clear title** and a description covering:

- What changed.
- Why it was needed.
- How you tested it.
- Related issues, if any.
- AI usage, if any ([AI Policy](AI_POLICY.md#pull-request-disclosure)).

## Questions?

Ask on our [Discord server](https://discord.gg/uh7gqDY6sz) or open a [GitHub issue](https://github.com/TayebYassine/Homestead/issues).
