package com.example.macrolock

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

class KeyCodeActivity : Activity() {
    private val first = StringBuilder()
    private val second = StringBuilder()
    private var stage = 1                 // 1: 입력, 2: 한 번 더 확인

    private fun d(v: Int) = Ui.d(this, v)
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun cur() = if (stage == 1) first else second

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Ui.BG_TOP
        window.navigationBarColor = Ui.BG_BOT
        render()
    }

    private fun isVol(k: Int) = k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isVol(keyCode)) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0 && cur().length < SecretKeys.MAX_LEN) {
            cur().append(if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) 'U' else 'D')
            render()
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (isVol(keyCode)) return true
        return super.onKeyUp(keyCode, event)
    }

    private fun reset() {
        first.clear(); second.clear(); stage = 1
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(16), d(16), d(16), d(24))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(Ui.chip(this, "← 뒤로") { finish() })
        head.addView(Ui.label(this, "  🔑 비상 해제 코드", 20f, Color.WHITE, true))
        root.addView(head)

        val card = Ui.card(this)
        (card.layoutParams as LinearLayout.LayoutParams).topMargin = d(14)
        card.addView(Ui.label(this,
            if (stage == 1)
                "볼륨 ▲▼ 키를 눌러 나만의 순서를 만드세요.\n" +
                    "${SecretKeys.MIN_LEN}~${SecretKeys.MAX_LEN}번이면 되고, 10번 이상을 권장해요.\n" +
                    "화면에는 몇 번 눌렀는지만 보여요."
            else "같은 순서를 한 번 더 눌러주세요.",
            14.5f, Ui.SUB))
        card.addView(Ui.label(this,
            if (cur().isEmpty()) "아직 누르지 않았어요" else "●".repeat(cur().length),
            26f, Color.WHITE).apply {
            gravity = Gravity.CENTER
            setPadding(0, d(18), 0, d(6))
        })
        card.addView(Ui.label(this, "${cur().length}번 입력", 13f, Ui.SUB).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, d(10))
        })

        if (stage == 1) {
            card.addView(Ui.primaryBtn(this, "다음 ›") {
                if (first.length < SecretKeys.MIN_LEN) toast("${SecretKeys.MIN_LEN}번 이상 눌러주세요")
                else { stage = 2; render() }
            })
        } else {
            card.addView(Ui.primaryBtn(this, "저장") {
                if (second.toString() == first.toString()) {
                    SecretKeys.save(this, first.toString())
                    toast("저장됨")
                    finish()
                } else {
                    toast("순서가 달라요. 처음부터 다시 해주세요")
                    reset()
                }
            })
        }
        card.addView(Ui.outlineBtn(this, "처음부터") { reset() })
        if (SecretKeys.isSet(this)) {
            card.addView(Ui.outlineBtn(this, "등록된 코드 삭제") {
                SecretKeys.clear(this)
                toast("삭제됨")
                render()
            })
        }
        root.addView(card)

        root.addView(Ui.label(this,
            "• 잠금 화면이 떠 있을 때 이 순서를 누르면 60초 동안 잠금이 풀리고 전원 메뉴가 열려요.\n" +
                "• 코드를 등록하면 잠금 중에는 볼륨 키가 소리 조절 대신 코드 입력에 쓰여요.\n" +
                "• 키 사이를 3초 넘게 쉬면 처음부터 다시 세요. 틀려도 아무 반응이 없어요.\n" +
                "• 짧은 시간에 너무 많이 시도하면 30분 동안 입력이 막혀요.\n" +
                "• 접근성 서비스가 켜져 있어야 해요.",
            12.5f, Ui.SUB))

        setContentView(ScrollView(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Ui.BG_TOP, Ui.BG_MID, Ui.BG_BOT))
            addView(root)
        })
    }
}
