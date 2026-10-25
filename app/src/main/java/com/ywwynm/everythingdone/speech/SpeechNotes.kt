package com.ywwynm.everythingdone.speech

import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.appwidgets.AppWidgetHelper
import com.ywwynm.everythingdone.database.ThingDAO
import com.ywwynm.everythingdone.helpers.AttachmentHelper
import com.ywwynm.everythingdone.managers.ThingManager
import com.ywwynm.everythingdone.model.Thing
import com.ywwynm.everythingdone.model.ThingBackground
import java.io.File

/** 首页语音结果提交与撤销共用既有记事、附件清理规则。调用方在主线程执行。 */
internal object SpeechNotes {
    fun create(text: String, background: ThingBackground, folderId: Long?, audio: File?): Thing {
        require(text.isNotBlank())
        val app = App.getApp()!!
        val manager = ThingManager.getInstance(app)!!
        val thing = Thing(-1, Thing.NOTE, background.color, manager.getHeaderId()).apply {
            setBackground(background); title = ""; content = text.trim(); this.folderId = folderId
            attachment = audio?.takeIf { it.isFile && it.length() > 44 }?.let {
                AttachmentHelper.SIGNAL + AttachmentHelper.AUDIO + it.absolutePath
            } ?: ""
        }
        manager.create(thing, true, false, inheritCurrentFolder = false)
        // 首页发布完成结果时再重载投影，保留插入前展示，供列表计算旧卡片的移动。
        App.consumeNewThingBackground()
        App.setJustNotifyAll(true)
        AppWidgetHelper.updateThingsListAppWidgetsForType(app, Thing.NOTE)
        return thing
    }
    fun undo(expected: Thing): Boolean {
        val app = App.getApp()!!
        val manager = ThingManager.getInstance(app)!!
        val dao = ThingDAO.getInstance(app)!!
        val current = dao.getThingById(expected.id) ?: return false
        if (current.createTime != expected.createTime || current.updateTime != expected.updateTime ||
            current.content != expected.content || current.title != expected.title ||
            current.attachment != expected.attachment || current.folderId != expected.folderId || current.state != expected.state) return false
        manager.trashThingsPreservingState(listOf(current), reload = false)
        val trashed = dao.getThingById(current.id) ?: return false
        manager.deleteThingsForever(listOf(trashed))
        app.addAttachmentsToDeleteFile(AttachmentHelper.getOriginalFiles(current.attachment)?.mapNotNull { it?.absolutePath } ?: emptyList())
        app.deleteAttachmentFiles()
        AppWidgetHelper.updateThingsListAppWidgetsForType(app, Thing.NOTE)
        App.setJustNotifyAll(true)
        return true
    }
}
