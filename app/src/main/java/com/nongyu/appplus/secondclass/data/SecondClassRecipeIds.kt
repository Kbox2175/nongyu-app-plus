package com.nongyu.appplus.secondclass.data

/**
 * 二课**按 id 查询类**端点的配方 id（后端 `internal/school/secondclass/recipe.go`）。
 *
 * ## 为什么写死在客户端
 * 配方**地址**由后端下发（`GET /school/secondclass/recipe/:recipeId`），
 * 但「用哪条配方」需要一个稳定标识——这个 id 是后端契约的一部分，
 * 与 dataType 一样属于受控词表。
 *
 * ## 为什么这些走 recipeId 而不是 dataType 缓存
 * 它们的入参是 `actId`（按活动查），而后端缓存键是 `userID:dataType`
 * （shared 类更是全局一份 `public:dataType`，**键里没有 actId**）。
 * 所以不能走 `GET /cache/:dataType` 的缓存读，会串到别的活动。
 * 客户端统一用 [SecondClassCacheRepository.fetchByRecipeId] 直取配方、按 actId 现场取数。
 */
object SecondClassRecipeIds {
    const val ACT_MEMBER_LIST = "secondclass.member.getActMemberList"
    const val ACT_EVAL_LIST = "secondclass.eval.getActEvalList"
    const val ACT_TRIVIA_LIST = "secondclass.trivia.getActTriviaList"
}
