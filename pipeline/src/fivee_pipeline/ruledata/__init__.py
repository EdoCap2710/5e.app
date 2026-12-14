"""Rules data: normalised mechanics for the character builder (data-format §11).

Each kind module turns an upstream record into a `RuleObj` (a JSON tree whose entry references
are still `RuleRef`s); `model.resolve_rules` turns the references into entry ids once every
entry exists.
"""
