# AI Dock has no reflection-based serialization; default R8 rules are sufficient.
# RemoteViews invokes framework View methods by name, which R8 never touches.
