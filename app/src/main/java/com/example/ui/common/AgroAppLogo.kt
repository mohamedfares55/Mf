package com.example.ui.common

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * شعار أجرو كورتكس — نفس اللوجو اللي في الفاتورة، مدمج كصورة جوه الكود
 * عشان يشتغل من غير أي ملف خارجي أو صلاحية إنترنت.
 */
object AgroAppLogo {

    private const val BASE64_PNG: String =
            "iVBORw0KGgoAAAANSUhEUgAAAOAAAADgCAMAAAAt85rTAAAAwFBMVEX2/PYAAAASptaQ8hSh4+8Zze0ajbNn6BQRc6io7lvV+6Na" +
            "rtFm0eb8/vsk0yCq8ZhRlbQXtyZg1lr5/Pf5/PfF+XEdzlgcs1uJuNFo15YA/////7YDouEIoasaw4kBd7gPVnsKe8EKm9K39vka" +
            "uGkAf/8Mls9xuO+5uf+GqroAf39JfJ51+XWv/63//wAjpat///+qqqp/f38AAP8AfwA/vz8wvU4A/wBGvlxZrtRe02Oy+KKn2Omm" +
            "2u0lv2gTrZpCh2GtAAAAQHRSTlP+AP7//v/+///+/v7+Cv7+///+X5z//v3//wEDDwz+BP//XxAPAp4QA/8C/wcJAaMCAwIBAgRl" +
            "Af9viV5tkY1rBmDMXwAAFAJJREFUeNrNnYl22zYWhkEaohaSFmtStmM3adJsTbN0nWmn05l5/7ca7ARALBcg5Ainp1msSPr43w0X" +
            "IIiqs4y+7x/V78ZxmiZkDfJX40h+yF/1qH5XeqCzwPX8V0KGooNx6v/uogEV3DgB2HQ9xzNBorJ0Ag5ljRnyIgHZ1+qz6RRjL9/r" +
            "ogDZVe/7VXAKkr9Xf0GA/KoXoZOMxWREhcQbUeExFpIRXZp4pWVcB9i/Pod4toxfDfA8tlkYMR/w4QnwCiBmA5bAOxzgiE8MSC7p" +
            "6/V4dEARc0VEubFltXEeEgAJYq6dokzrnArw7fd7OOGUaacoxzpL5L3D4bRnhCl5MUNElCFfidAp+PanBEJmp2cGfPihTNnC+K6u" +
            "rpIkzBIRfQ35uANeMcAkCTNETAL8oXpfpuqUfIQwEZCJeCbAh/fVa1SI76QAEwKpGGlmCgf8uar+LsWnBEz2wmQzRXDzRP/BqLCB" +
            "MsB0whQzhQK+r97jgnwzYI6RMjMtC1iU76TzZRlpAiEChpd/dfgMDpgvIXFEWKiBAD78TPnwmfgyJYQSAgB/JK8qx3da8OUSTqBg" +
            "Ggd8W333U1uMb+/gy0j38GAaBfyO8rXn5cuUkBL+shbwbfW8bgsJ6LbPFRJCgmkE8Dnj6/C54stKCSnh4xpAql/dlokwfAboBTxl" +
            "E/b5gG+rb+tSBuri227XSxgjDAE+/Pj8HRPwXAFGA8z2QroY1ecBPjyv3hU0UK95rpVwCmZ8FEoQhK8uZ6BXV1+DEAX4vq+bQgZ6" +
            "iApIAY+ZgLRqSwekfBSwhIAQvjUShgiRNwGSAFo3RWqYg7eCKUboD6UokCAKeSCUbw2gnxB5Aqjg64oABvm2hQg9gQYFAmhBAQO6" +
            "Wckwe8G7SgD8lgaYulCOjwaYIvWMN9CggAPWZSLMKQqoEeYDetwQ+R2wrp9EQFPCfBv1uCHyO2DYA3ExPjOSrpDQ6YbI64BBD8R0" +
            "rI+gZVOF0w0XgA8P0kADgISuAxGmCrgO0GWkaCnguzpqobij0/w44SEZcJWNuowULUq07yWfHxDjtgUR+kOof25/WkO4NFIL8Lfv" +
            "pIEGLbRrm6buOgCgl29/FhtdGinyGWjEQglgnNAr4P5sgAsjNQHfPswCtoEQ07GXbGKEIQHLt5/cEiLLA99BLFQAEgmDfhgUcL8u" +
            "jno/1pYQOVNg0EIJnwDkGuIMAU8rAQNp2IozBuBbZaChOlQDpIR+xBDgaQ0gxqFCwzRSZHcp2GggLqibqfPFB3+jfhUgLTPox4Ik" +
            "RHobVAnYhJMEBdxsNiYiThIwHxALvg4mIXIJGE0SHHAzBySXoZ4FUOKFIvhYvXYBzkVoZCrILXSzcSBiC9CPEEwTcTwy/DZqSIjc" +
            "AtbRJLGRYzZUC9EPeMpZZ+KBReIFAXUvRB4BQ4CtASgRN3ZEDVhoOqCi6+SnBgB1CZFbwHAhqpKEiUhDk+YZh+Pei5AIuKDjgBAJ" +
            "ZwWf13MMjccYE5ARNo2owMW/JYD7ZEDHxifswqOEOCThgwWoCdg0oDrN4YeaM9KXHo/OHRUM8AgDVGwLvDDgLCFSe0UaKGA749Xu" +
            "IX1xSciq0OPhEEghGp/A27hHyAmRDfi8et4wE2OWVncgF/QPGW4o4V7vXu+FgD5AnS+MFwFUPUQF+FOjjbWAKqAeGOFWB2SzIU8z" +
            "SuMzc0Iy4GQCPggBFSBeByhF5Gaqrz9QvoOn3bZXS4Sz620yAZWEHPBN9b/SgDxlYNsR5XTWMVdUfJ6o6QDE8e4MkiHGGM9CgDV0" +
            "iCJcOqINeNov8A5aUtjERqSf8PDzDPiGWegL8t+LFwUBZaw5iIy4NQDNMCPlg4kHAeyrHzTAn16oURBQOaJjl71pokI+BBQPAjjx" +
            "OQU3UXR3O4+75sVqQFWgaoR7vaVkCmjIt9kUAUS8HkVMwDe3OuDdKkDKZswy+HtxQjegzrexKvl8wNdMQg7431uD8Nmz4ypAo4DT" +
            "NZxvx9LnUuLvmHw1mC8K+B/mhBTwD0NAMm7WANozqVbkK0koAJWA4q/w3MsqY6IYv/6NA1oWuh7QmmbInQyccM7zFl8nE+ymGCDd" +
            "LksA/1H9szTg/C3lXg1upUcFKLO/xlen8UUqGfKWf1MbJYC/VyKGXl9fFwDcbBYzqW4mPJqAJLwc9VbrJmFEAXH1KwX8vXpzJ/Ak" +
            "YQCQzpYaF1ZtTaJsNxRWetRNdM7uie4HBOwJIao+EQu91kZMQTegaZtzW1Eaqfgy8r5kGXEsvsKAtB5FxAX/MgCvoybaxLyvtvqm" +
            "3Eol4by962iFzyQ+AOBEbymr/qhurpMAWxBgbc33u0XTVMvuVmiCkUbSIHV7Mg9Ev1afbMCbm5tjbPEzUJ75Zk8WoNAS6/OvNAXj" +
            "gH31M/pcIQvwmgIecwDDhLaEB3upSq+CVgOy5h5xQvSp+isN0BtlyEeqGjsu4XIpTvw7rcxbDTgRQJSqoB+QTeT8Cjp6rRgvGwRQ" +
            "wHiMoYC/oKrfW4DbbQgwEGVihMtLbgk4KwgRMAZIf07TxOfjjcUXB2y889sIYYRPL3/WxphOAv77eLM18CjgPgCIQ4DsO3t/bn0n" +
            "i8+YZlGJ2B9WAY4CcLvV+QhhDLAJtJk6j5MuGuYYB/hE68KjZB2fSyhAxADNcRO6h4FGGQ+BIHTTN7aEdoAx5ev47H7jB0RxwIkA" +
            "HtIBPTYqdz913tapEUiXV8LE6zZewPguKwFI9OtdgNsgoDfKNGKF0Nsc1m3Uq3TdaXzZgGIbRk8B9w7AfWih3GujcUL1tewI6uGr" +
            "c+s0cQUIIDrub5IA/U4oCBlgGwPswgJu3E0eYMNJAxw9gMeQ/N45ISPEfkJlo+QVQxMS0J56JWV5pHYkj1mAgUkvW13kywsOwmZo" +
            "Z0CnFXQ6X+0109hGTnwvXjGiCR1SAVEEsBUaun4qbdQDuOnw3B4VRXtGiCGA4oMmD+BV8GY+vxPKrQiU0GGkOqAzFPMI1dVBB6zr" +
            "mIVagA4bjQF6qzWO2GLsLGk0QGecdfDVziyPo4D3/BXsiKbjfr8EDIbRYOep0Qitoo78oPMDtsI+22CzHCQgvjf2XB3pMroJGJdw" +
            "FyKs3YQKcN6rYdbi3gxqzDPiAlqbyhYSXsUAiQftdkEJ+epuWxuEIcBwhaD3RAAC2vsC95aE8V2N7bDbvYIQNjphAFCsd3f1uQCv" +
            "TL4oYEhCjdA00hnQVkpcj+AOh5lvJSBoXyr54rtdKFdIwhoECOCTrSwYnwl4XAJG7rHhEirCZkFIftYqN3QAugwUtEOlBQDaLzkY" +
            "EgK3FmuETdPYk3wGKAPNMg+agC3AAZP4WieguN0UBshmhSZg45FQ03AGbA2zjRqo6im30QjDrr19EZxb4yK3m5JASgk1wMYGHOgH" +
            "YW2C7ACUE6xYANW0jgF2DsCDe2dc5EJJCRsfIfM4TUIKiGzAFm6fkBv72b1/DsB98r2KLBcyCbVNYHOHSRqp6HE0OuDsmJwP4cAc" +
            "M42PCdjCbnGI2ShmNrozAJVUDHAnjJQGpIZ3Dm1AHvUxLsbnEtBDGLvnW0hIhLIJ2f+ZAUsjFYCtDVjbVpywBBcQEHgbTvQmGzch" +
            "x2QKSiMlL/QAdsqIywno2lLvDjOHmIQszpCqVGKZuPQPHIlYcyMm+yagUjgOCDo5hFyqwRR6CtsoUELJZenJCLE00p06f0cBqggT" +
            "B4TxkW806AJOEhD5AGOEO99oeD2z430mQkTJTUABvJhVuTvKkPv26aUa9BiqAR72Gfd8GxI6CJUXCkJLQSFg28b5QCe/MFtvTcAx" +
            "GEchhE0YcNeqZLibWzKtnPeLNmtTR+deCCZgY1yKUQEi98mfUUC/hhKw1iScAdumUTmkjfLBTu7hAhohZkT9HEdPWUaK24WEIr6o" +
            "XMi9sGt1wKFpGoiAaXy2gGxtQgPMkFAVNCafqHGYEyovHJrhXgPUBAzPnIEnL3EDNYsBDTBXQsMNWQEqy5hdbUpIIrgOKMKrP4SK" +
            "XAM9OYtdKns7To8qHfCUIyF1KOmH4lvNgLUoZ9jrDMBBpghRxgX4EIIbqAVYoWpaLaEeadQ322kSCtfD9xZgqHslKx/wwVm8HLJe" +
            "TpewR4CEaYQz4E4AityLP3xYAjau/qMQr4Uf7CZ82RJwNADzJVQtGsrE/VCmClFyc5p7uWRAxOQWet/ulgI2PFLBDuUxBbRmghSw" +
            "NwBPp8zzQchX1RNio0UdZqT3GOlHUNxzY+XKq1WpWXwmHxyP2VDTDHa87U1An5GCzmqnhI23btvJXoV69VyDv5pFa1SiSZJP1usL" +
            "hyWAj1qUoXscHRKC3FBcRC+gDC/abk5mqTsGqLgUXop8is9uVdDdhr0OyAj3mUbKHNGPaH04nmPTq1c7Y948pKmnHLBZFAQccESW" +
            "kV7lEwZEtCTUyjwJKAInXwFHaXyDM2OODLBHUQmBRiomnG7Aj8NyNyW/HK8EHskcgi7tyEGZIZYVHYWjO++LScjWVn0iDi32ziYl" +
            "3T3OOPBTVLOOkoDdVmA6oVdC8FMv/IgOQJk7pXI5p0WSz2vcU/5JAI4ACVOOA9OyvimhvV1UAL6q02Km0wFdAvIbQz6ZTug9Ezvl" +
            "wDO3iHaUU63xNafNa3yL9+gJHKpsJ/QZaRohRVzME+0Nsa2YTHWr+dxzKnqnOQMcgYQpR7qxlGEhWhKyllyz6mEBvB3QuM8DHwXg" +
            "o22j3hPfEg+tWyCaHT2Mh9V8WPK5JlV99Znf4tr3CAHdMJWQ1jaDIaHuqINYnVnP53wXdhs2A6wmBHXDxIMH+Z61wVnOsAWL9n4V" +
            "XxtoSvHzOjigS0L3wWDpRytivbM4DCbgsC5+BhxQHteBKqeN+t0QWrSZIXWQhqpJSFs0w4r0xwqYnb+rPx8U4LBRr5HmHY+J1XT4" +
            "oyIk1B+HNp+va/lWHV/XTZwoIwBdEpYkFDOjl4SwnbsWH4dcD+R8YubvtoJeP8vCYaPsLlT/uWgZiPQLvZzjJv4w6B6ZzDf3XN1v" +
            "0uvnyfSuZ5d6H2OSR4g1wpWAED7zwByXjYZPX8wiJFn/5UsZaGjk+YCzw2esq28eeeQKM74FJ3V+QTphJwhFT/v+Q44Lyt3gYT7r" +
            "0CqvhGHCQ7IbDgTwJXNDOu5zZrc8fDb8ptIuJqA6OM6eUsyBxn8OcUZCHAYuYYvz5rdyByoDDE1DFifj9e5HJAee15JJuNvNsQHn" +
            "4LW12Kkaar0tj/7rXZlCRhr/YdmpiLwRqta1M6xT7tVsgq3Fvv9in07Z+55yXZhQ1qXpgKL21Pf1o6iAGqBPQg+h2LmeTdi0qb1P" +
            "3jyTgG349M0loF9Ci9C8uyIZUc0tkiYSWAZPsRYcbnM4j8ANSGie8rbYnZ+YMGiXT7VoMFy9tlZb/eo63IVzH2JcPfqfNX8wNz07" +
            "EQ/JhDvo7h6KN+9lbGJPZBv1x2ZqgAEJFeHWMa7UoagJ08M5W8TudNTUkxYaWdb2HSQe8EJFuHUSJiLOve+mDYso7tKTe1DZ9KiO" +
            "tRkNAU3AgIRBwq129Cu8m6mn/JjryV3gYv4HF9B8WkFIwqCVSkPdHw/QNRrV+mYrLl7b1HdJN6H5rTOELh6o4Z5UKEJ+UOh2u11v" +
            "qdqS/rDQRNxFwfDkrRl8/XCI8gUfqBE2UlWYbr2Dq3hMXfDWVgVFEd5K25R7MOTKdrRADz8SJSwhmo9CDSNyxuget3nBmyojJxgd" +
            "W+S1d/HvdrBNsZGH2kQkjJupckbCeIxuF+aNP7kC2qqxuJVGzd6jabN/DAOG4wyMkB32IRiPkWdHdBqhVmiat9E0yjyjhh99sFTU" +
            "SCFmakP6jhdityQPautI47iBRvgfdM824NFgUSOFxBrFSIaCtAd3uGfD8o4Lz5ZYQFUHebhb1EglIQiRQ4oh0TjzMz4ifML7YGU5" +
            "6PF8ACNFB+6JexChjWmM2zs2fHz8Bi/orGNyPZveBRg1UoUIElGeh/XNN9/IX9W4U8MBKLcGQeeN0EdkenqIHkQwnwHmgrRTA9uN" +
            "mdC7AT/kFOKGc8aIqnhtjwXh7a1FqNRM2V6S8JhaiBvCXfHaPzjf9a0kvDPDTdL2i6QHDYPcUDIewojX10FCcSbt3ZIwcXNQ2qOi" +
            "YW4oIUMyXkPG7TLWDIl7nxIf9p1DuN/nATqi6TCk7g1Kflw7NNCYzuhghPHNiAyuS122GL18fsAkQuaLrESxDheC4km+4dmzjEWZ" +
            "AF8IEBZKDRkXjNfxJKHwbm6e0acIpK9ZkAD6JQMwmVAwMsQbF2Ig0//J6Che+oroVPV+AUOANFlMqZ82y0iHzuirYP6kLyRsfH6R" +
            "wdeH+IKASaHU4Y4Sk4NKSAp1q9XbjO14zN4R21chvjBgHqGCFFMjhWkMZpFyaojyR4QvAujYapmIeTiGBl6DJvgeqzWA2RouSVXH" +
            "ExUcMf3igNXnKj3SPNWYevpMkJWAVMPpYvn6aj0gfZOLJJwqAB8EkObR8fL4xmB+TwK8SEIgHwywUDB92vCZBnhphGA+MOBFBdMJ" +
            "zgcHpG85Xor7wfkSAKlT95dhno9wvhTAyzDTKVp9rgC8ADNNMs90wKp//KoiTmnmmQH4dUVMli8HkMWa6Wslh2S+DEB2FZ8eceoz" +
            "5MsEZBdyfHrrzOHLA2Qf9viEiONjJl42ILfTJ0IcM61zHWD15YkQGd6X6ukBuVOcG5Hh9Su+5BpAlvfPikjxPvervuI6QI54pqRB" +
            "E0Ny4VIckK1gnENGbpv96q+3HlA4Y1EZmXgF6EoBShnLME59IfFKAioZ+3EV5DT25cQrDKiuejbjNPba21wgIP9yEjKJcprh+rLf" +
            "qDCg+JJf+K8jRMtpHPszwZ0JUG6VUr8jnEs9yV9RMoH0eBY4Ov4Py/YlnlTvBrAAAAAASUVORK5CYII="

    val bitmap: ImageBitmap by lazy {
        val bytes = Base64.decode(BASE64_PNG, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size).asImageBitmap()
    }
}

/** الشعار كدائرة بيضاء بحجم [size] — يُستخدم في هيدر الشاشات. */
@Composable
fun AgroLogoBadge(size: Dp = 40.dp) {
    Image(
        bitmap = AgroAppLogo.bitmap,
        contentDescription = "شعار أجرو كورتكس",
        modifier = Modifier.size(size)
    )
}
