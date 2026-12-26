package com.example.data.util

import com.example.data.model.AgentProfile
import com.example.data.model.AgentTask
import com.example.data.model.AiActionLog
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionEntry
import com.example.data.model.Customer
import com.example.data.model.FamilyGroup
import com.example.data.model.Lead
import com.example.data.model.MessageLog
import com.example.data.model.MessageTemplate
import com.example.data.model.Policy
import com.example.data.model.PremiumPayment
import com.example.data.model.Reminder
import com.example.data.model.ScannedDocument
import com.example.data.model.ServicingCase
import org.json.JSONArray
import org.json.JSONObject

object AgentDataExporter {
    const val SCHEMA_VERSION = "phase-3-full"

    fun buildExportJson(
        profile: AgentProfile?,
        customers: List<Customer>,
        policies: List<Policy>,
        documents: List<ScannedDocument>,
        reminders: List<Reminder>,
        leads: List<Lead> = emptyList(),
        tasks: List<AgentTask> = emptyList(),
        messageTemplates: List<MessageTemplate> = emptyList(),
        messageLogs: List<MessageLog> = emptyList(),
        premiumPayments: List<PremiumPayment> = emptyList(),
        familyGroups: List<FamilyGroup> = emptyList(),
        servicingCases: List<ServicingCase> = emptyList(),
        commissionConfigs: List<CommissionConfig> = emptyList(),
        commissionEntries: List<CommissionEntry> = emptyList(),
        aiActionLogs: List<AiActionLog> = emptyList(),
        exportedAt: String = Formatters.todayIso(),
    ): String {
        return JSONObject().apply {
            put("exportedAt", exportedAt)
            put("app", "AgentPro CRM")
            put("schemaVersion", SCHEMA_VERSION)
            put("agent", JSONObject().apply {
                put("displayName", profile?.displayName ?: "")
                put("email", profile?.email ?: "")
                put("mobile", profile?.mobile ?: "")
                put("agentCode", profile?.agentCode ?: "")
                put("branchName", profile?.branchName ?: "")
                put("leadDaysCsv", profile?.leadDaysCsv ?: "15,7,3,0")
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("fullName", c.fullName)
                        put("dob", c.dob)
                        put("anniversaryDate", c.anniversaryDate)
                        put("mobile", c.mobile)
                        put("email", c.email)
                        put("address", c.address)
                        put("notes", c.notes)
                        put("preferredContactMode", c.preferredContactMode)
                        put("consentCaptured", c.consentCaptured)
                        put("whatsappOptIn", c.whatsappOptIn)
                        put("smsOptIn", c.smsOptIn)
                        put("optedOutAll", c.optedOutAll)
                        put("archived", c.archived)
                    })
                }
            })
            put("policies", JSONArray().apply {
                policies.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("customerId", p.customerId)
                        put("policyNumber", p.policyNumber)
                        put("planName", p.planName)
                        put("planNumber", p.planNumber)
                        put("sumAssured", p.sumAssured)
                        put("premiumAmount", p.premiumAmount)
                        put("frequency", p.frequency)
                        put("commencementDate", p.commencementDate)
                        put("nextDueDate", p.nextDueDate)
                        put("maturityDate", p.maturityDate)
                        put("status", p.status)
                        put("nomineeName", p.nomineeName)
                        put("nomineeRelation", p.nomineeRelation)
                        put("unverifiedFields", p.unverifiedFieldsCsv)
                    })
                }
            })
            put("documents", JSONArray().apply {
                documents.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("customerId", d.customerId)
                        put("policyId", d.policyId)
                        put("docType", d.docType)
                        put("fileName", d.fileName)
                        put("ocrStatus", d.ocrStatus)
                        put("sha256Checksum", d.sha256Checksum)
                    })
                }
            })
            put("reminders", JSONArray().apply {
                reminders.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("customerId", r.customerId)
                        put("policyId", r.policyId)
                        put("title", r.title)
                        put("dueDate", r.dueDate)
                        put("status", r.status)
                        put("followUpNote", r.followUpNote)
                    })
                }
            })
            put("leads", JSONArray().apply {
                leads.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("fullName", l.fullName)
                        put("mobile", l.mobile)
                        put("email", l.email)
                        put("source", l.source)
                        put("stage", l.stage)
                        put("priority", l.priority)
                        put("nextFollowUpDate", l.nextFollowUpDate)
                        put("convertedCustomerId", l.convertedCustomerId)
                        put("notes", l.notes)
                    })
                }
            })
            put("tasks", JSONArray().apply {
                tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("customerId", t.customerId)
                        put("policyId", t.policyId)
                        put("title", t.title)
                        put("taskType", t.taskType)
                        put("dueDate", t.dueDate)
                        put("priority", t.priority)
                        put("repeatSchedule", t.repeatSchedule)
                        put("status", t.status)
                        put("completedAtIso", t.completedAtIso)
                    })
                }
            })
            put("messageTemplates", JSONArray().apply {
                messageTemplates.forEach { tm ->
                    put(JSONObject().apply {
                        put("id", tm.id)
                        put("title", tm.title)
                        put("category", tm.category)
                        put("channel", tm.channel)
                        put("body", tm.body)
                        put("dltTemplateId", tm.dltTemplateId)
                        put("promotional", tm.promotional)
                        put("approved", tm.approved)
                    })
                }
            })
            put("messageLogs", JSONArray().apply {
                messageLogs.forEach { ml ->
                    put(JSONObject().apply {
                        put("id", ml.id)
                        put("customerId", ml.customerId)
                        put("policyNumberSnapshot", ml.policyNumberSnapshot)
                        put("channel", ml.channel)
                        put("templateTitle", ml.templateTitle)
                        put("consentVerified", ml.consentVerified)
                        put("status", ml.status)
                        put("statusNote", ml.statusNote)
                    })
                }
            })
            put("premiumPayments", JSONArray().apply {
                premiumPayments.forEach { pay ->
                    put(JSONObject().apply {
                        put("id", pay.id)
                        put("customerId", pay.customerId)
                        put("policyId", pay.policyId)
                        put("amountPaid", pay.amountPaid)
                        put("paidDate", pay.paidDate)
                        put("receiptNumber", pay.receiptNumber)
                        put("paymentMode", pay.paymentMode)
                        put("notes", pay.notes)
                    })
                }
            })
            put("familyGroups", JSONArray().apply {
                familyGroups.forEach { fg ->
                    put(JSONObject().apply {
                        put("id", fg.id)
                        put("familyName", fg.familyName)
                        put("headCustomerId", fg.headCustomerId)
                        put("memberCustomerIdsCsv", fg.memberCustomerIdsCsv)
                        put("authorizationConfirmed", fg.authorizationConfirmed)
                        put("sensitiveDataRestricted", fg.sensitiveDataRestricted)
                        put("followUpNotes", fg.followUpNotes)
                    })
                }
            })
            put("servicingCases", JSONArray().apply {
                servicingCases.forEach { sc ->
                    put(JSONObject().apply {
                        put("id", sc.id)
                        put("customerId", sc.customerId)
                        put("policyId", sc.policyId)
                        put("caseType", sc.caseType)
                        put("status", sc.status)
                        put("title", sc.title)
                        put("targetDate", sc.targetDate)
                        put("restrictedSensitive", sc.restrictedSensitive)
                        put("documentsReceivedCsv", sc.documentsReceivedCsv)
                        put("pendingItemsCsv", sc.pendingItemsCsv)
                    })
                }
            })
            put("commissionConfigs", JSONArray().apply {
                commissionConfigs.forEach { cc ->
                    put(JSONObject().apply {
                        put("id", cc.id)
                        put("planCategory", cc.planCategory)
                        put("firstYearRatePct", cc.firstYearRatePct)
                        put("renewalRatePct", cc.renewalRatePct)
                        put("sourceNote", cc.sourceNote)
                        put("effectiveFromIso", cc.effectiveFromIso)
                    })
                }
            })
            put("commissionEntries", JSONArray().apply {
                commissionEntries.forEach { ce ->
                    put(JSONObject().apply {
                        put("id", ce.id)
                        put("policyId", ce.policyId)
                        put("amountCredited", ce.amountCredited)
                        put("creditedDate", ce.creditedDate)
                        put("entryType", ce.entryType)
                        put("statementRef", ce.statementRef)
                        put("notes", ce.notes)
                    })
                }
            })
            put("aiActionLogs", JSONArray().apply {
                aiActionLogs.forEach { log ->
                    put(JSONObject().apply {
                        put("id", log.id)
                        put("actionType", log.actionType)
                        put("promptSummary", log.promptSummary)
                        put("responseSummary", log.responseSummary)
                        put("modelUsed", log.modelUsed)
                        put("humanConfirmed", log.humanConfirmed)
                    })
                }
            })
        }.toString(2)
    }
}
