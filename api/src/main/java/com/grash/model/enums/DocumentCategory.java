package com.grash.model.enums;

/**
 * Document-center category of a {@link com.grash.model.File}. Stored by name (VARCHAR), so the order
 * of the constants can change without a data migration. Deliberately independent from
 * {@link FileType}, which drives the MOD-004B Content-Disposition policy and must not be reused as a
 * business category.
 *
 * <p>The list targets a wood-based furniture plant (CNC machining centres, edge banders, forklifts,
 * IT infrastructure) operating under Polish regulations (UDT, BHP). Labels live in the frontend
 * translations.
 */
public enum DocumentCategory {
    /** DTR / user and maintenance manual. */
    MANUAL,
    /** Electrical/pneumatic schematics, drawings, spare-part lists. */
    TECHNICAL_DOCUMENTATION,
    /** EC declaration of conformity, CE marking, certificates. */
    CE_CERTIFICATE,
    /** Technical inspection authority (UDT): decisions, inspection reports for forklifts, vessels, cranes. */
    UDT,
    /** Periodic inspection or measurement report (electrical measurements, thermography...). */
    INSPECTION_REPORT,
    /** Report of an intervention by an external service technician. */
    SERVICE_REPORT,
    /** Warranty card, service or maintenance contract. */
    WARRANTY_CONTRACT,
    /** Invoice, offer, purchase order, delivery note. */
    PURCHASE_DOCUMENT,
    /** CNC programs, machine parameter backups, device configuration backups. */
    CNC_PROGRAM_BACKUP,
    /** IT configuration and documentation, software licences. */
    IT_CONFIGURATION,
    /** Health and safety (BHP): workstation instructions, risk assessment. */
    OHS_SAFETY,
    /** Safety data sheet (glues, oils, lubricants, varnishes). */
    SAFETY_DATA_SHEET,
    OTHER
}
