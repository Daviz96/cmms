package com.grash.dto.filelibrary;

/** How a file is referenced by an entity. Only {@link #FILE} links can be added/removed from the document center. */
public enum FileAssociationRelation {
    /** Entry of the entity's attachment list. */
    FILE,
    /** Main image of the entity. */
    IMAGE,
    /** Signature of a work order. */
    SIGNATURE,
    /** Attachment of a task of the work order / preventive maintenance. */
    TASK,
    /** Attachment of a comment of the work order. */
    COMMENT,
    /** Audio description of a request. */
    AUDIO
}
